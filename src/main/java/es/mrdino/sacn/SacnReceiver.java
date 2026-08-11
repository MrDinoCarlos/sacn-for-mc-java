package es.mrdino.sacn;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.InetSocketAddress;
import java.net.MulticastSocket;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * UDP multicast receiver for sACN / E1.31 DMX data packets.
 */
public final class SacnReceiver implements AutoCloseable {
    private static final int RECEIVE_BUFFER_BYTES = 1500;
    private static final int SOCKET_TIMEOUT_MS = 1000;

    private final SacnPacketListener listener;
    private final SacnReceiverErrorHandler errorHandler;
    private final int port;
    private final Object lifecycleLock = new Object();
    private final List<GroupMembership> memberships = new ArrayList<>();

    private volatile boolean running;
    private volatile Set<Integer> subscribedUniverses = Set.of();
    private MulticastSocket socket;
    private Thread thread;

    /**
     * Creates a receiver on the default sACN UDP port with no-op error handling.
     *
     * @param listener packet callback
     */
    public SacnReceiver(SacnPacketListener listener) {
        this(listener, exception -> {
        }, SacnPacketParser.DEFAULT_PORT);
    }

    /**
     * Creates a receiver on the default sACN UDP port.
     *
     * @param listener packet callback
     * @param errorHandler non-fatal error callback
     */
    public SacnReceiver(SacnPacketListener listener, SacnReceiverErrorHandler errorHandler) {
        this(listener, errorHandler, SacnPacketParser.DEFAULT_PORT);
    }

    /**
     * Creates a receiver on a custom UDP port.
     *
     * @param listener packet callback
     * @param errorHandler non-fatal error callback
     * @param port UDP port to bind
     */
    public SacnReceiver(SacnPacketListener listener, SacnReceiverErrorHandler errorHandler, int port) {
        this.listener = Objects.requireNonNull(listener, "listener");
        this.errorHandler = Objects.requireNonNull(errorHandler, "errorHandler");
        this.port = port;
    }

    /**
     * Starts the receiver and subscribes to the provided universes.
     *
     * @param universes universes to join; invalid values are ignored
     * @throws IOException if the UDP socket cannot be created or bound
     */
    public void start(Set<Integer> universes) throws IOException {
        synchronized (lifecycleLock) {
            if (running) {
                setSubscribedUniverses(universes);
                return;
            }
            subscribedUniverses = sanitizeUniverses(universes);
            socket = new MulticastSocket(null);
            socket.setReuseAddress(true);
            socket.bind(new InetSocketAddress(port));
            socket.setSoTimeout(SOCKET_TIMEOUT_MS);
            joinSubscribedGroups(socket, subscribedUniverses);
            running = true;
            thread = new Thread(this::receiveLoop, "sacn-receiver-" + port);
            thread.setDaemon(true);
            thread.start();
        }
    }

    /**
     * Replaces the active universe subscriptions.
     *
     * @param universes universes to join; invalid values are ignored
     * @throws IOException if leaving or joining multicast groups fails
     */
    public void setSubscribedUniverses(Set<Integer> universes) throws IOException {
        synchronized (lifecycleLock) {
            Set<Integer> sanitized = sanitizeUniverses(universes);
            subscribedUniverses = sanitized;
            if (socket == null || socket.isClosed()) {
                return;
            }
            leaveGroups(socket);
            joinSubscribedGroups(socket, sanitized);
        }
    }

    /**
     * Reports whether the receive loop is active.
     *
     * @return true after start and before close
     */
    public boolean isRunning() {
        return running;
    }

    /**
     * Returns the currently subscribed universes.
     *
     * @return immutable set of valid universe numbers
     */
    public Set<Integer> subscribedUniverses() {
        return subscribedUniverses;
    }

    /**
     * Stops receiving and leaves joined multicast groups.
     */
    @Override
    public void close() {
        MulticastSocket socketToClose;
        synchronized (lifecycleLock) {
            running = false;
            socketToClose = socket;
            socket = null;
            if (socketToClose != null && !socketToClose.isClosed()) {
                leaveGroups(socketToClose);
                socketToClose.close();
            }
        }
    }

    private void receiveLoop() {
        byte[] buffer = new byte[RECEIVE_BUFFER_BYTES];
        while (running) {
            MulticastSocket currentSocket = socket;
            if (currentSocket == null || currentSocket.isClosed()) {
                return;
            }
            try {
                DatagramPacket datagram = new DatagramPacket(buffer, buffer.length);
                currentSocket.receive(datagram);
                SacnPacket packet = SacnPacketParser.parse(datagram.getData(), datagram.getLength());
                if (subscribedUniverses.isEmpty() || subscribedUniverses.contains(packet.universe())) {
                    listener.onPacket(packet, datagram.getAddress(), datagram.getPort());
                }
            } catch (SocketTimeoutException ignored) {
            } catch (IOException exception) {
                if (running) {
                    errorHandler.onError(exception);
                }
            } catch (SacnParseException exception) {
                errorHandler.onError(exception);
            }
        }
    }

    private void joinSubscribedGroups(MulticastSocket targetSocket, Set<Integer> universes) {
        if (universes.isEmpty()) {
            return;
        }
        List<NetworkInterface> interfaces = multicastInterfaces();
        for (int universe : universes) {
            for (NetworkInterface networkInterface : interfaces) {
                try {
                    InetSocketAddress group = new InetSocketAddress(SacnMulticastAddress.forUniverse(universe), port);
                    targetSocket.joinGroup(group, networkInterface);
                    memberships.add(new GroupMembership(group, networkInterface));
                } catch (IOException | IllegalArgumentException exception) {
                    errorHandler.onError(asException(exception));
                }
            }
        }
    }

    private void leaveGroups(MulticastSocket targetSocket) {
        for (GroupMembership membership : memberships) {
            try {
                targetSocket.leaveGroup(membership.group(), membership.networkInterface());
            } catch (IOException exception) {
                errorHandler.onError(exception);
            }
        }
        memberships.clear();
    }

    private static Set<Integer> sanitizeUniverses(Set<Integer> universes) {
        if (universes == null || universes.isEmpty()) {
            return Set.of();
        }
        Set<Integer> sanitized = new HashSet<>();
        for (int universe : universes) {
            if (SacnMulticastAddress.isValidUniverse(universe)) {
                sanitized.add(universe);
            }
        }
        return Set.copyOf(sanitized);
    }

    private static List<NetworkInterface> multicastInterfaces() {
        List<NetworkInterface> interfaces = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> allInterfaces = NetworkInterface.getNetworkInterfaces();
            while (allInterfaces.hasMoreElements()) {
                NetworkInterface networkInterface = allInterfaces.nextElement();
                if (canUseForMulticast(networkInterface)) {
                    interfaces.add(networkInterface);
                }
            }
        } catch (SocketException ignored) {
        }
        return interfaces;
    }

    private static boolean canUseForMulticast(NetworkInterface networkInterface) {
        try {
            return networkInterface.isUp()
                    && networkInterface.supportsMulticast()
                    && !networkInterface.isLoopback();
        } catch (SocketException exception) {
            return false;
        }
    }

    private static Exception asException(Exception exception) {
        return exception;
    }

    private record GroupMembership(InetSocketAddress group, NetworkInterface networkInterface) {
    }
}
