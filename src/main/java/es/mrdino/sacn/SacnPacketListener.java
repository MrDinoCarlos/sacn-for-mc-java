package es.mrdino.sacn;

import java.net.InetAddress;

/**
 * Receives parsed sACN packets from a {@link SacnReceiver}.
 */
@FunctionalInterface
public interface SacnPacketListener {
    /**
     * Called for each valid packet accepted by the receiver.
     *
     * @param packet parsed packet data
     * @param remoteAddress source IP address of the UDP datagram
     * @param remotePort source UDP port of the datagram
     */
    void onPacket(SacnPacket packet, InetAddress remoteAddress, int remotePort);
}
