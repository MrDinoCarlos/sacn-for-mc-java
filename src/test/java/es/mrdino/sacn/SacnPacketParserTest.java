package es.mrdino.sacn;

import java.util.Arrays;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

public final class SacnPacketParserTest {
    private static final UUID CID = UUID.fromString("12345678-9abc-def0-1234-56789abcdef0");

    public static void main(String[] args) throws Exception {
        SacnPacketParserTest test = new SacnPacketParserTest();
        test.parsesDmxDataPacket();
        test.parsesPreviewFlag();
        test.rejectsWrongRootVector();
        test.rejectsUniverseZero();
        test.buildsMulticastAddress();
    }

    private void parsesDmxDataPacket() throws Exception {
        byte[] dmx = new byte[]{1, 2, 3, 4};
        byte[] packet = packet(7, 42, 0, dmx);

        SacnPacket parsed = SacnPacketParser.parse(packet, packet.length);

        assertEquals(CID, parsed.cid());
        assertEquals("JUnit Source", parsed.sourceName());
        assertEquals(100, parsed.priority());
        assertEquals(7, parsed.universe());
        assertEquals(42, parsed.sequenceNumber());
        assertEquals(0, parsed.startCode());
        assertArrayEquals(dmx, parsed.dmxData());
        assertTrue(parsed.isDmxStartCode());
        assertFalse(parsed.previewData());
    }

    private void parsesPreviewFlag() throws Exception {
        SacnPacket parsed = SacnPacketParser.parse(packet(1, 1, 0x80, new byte[]{10}), 127);

        assertTrue(parsed.previewData());
        assertFalse(parsed.streamTerminated());
    }

    private void rejectsWrongRootVector() {
        byte[] packet = packet(1, 1, 0, new byte[]{1});
        packet[21] = 0x05;

        assertThrows(SacnParseException.class, () -> SacnPacketParser.parse(packet, packet.length));
    }

    private void rejectsUniverseZero() {
        byte[] packet = packet(0, 1, 0, new byte[]{1});

        assertThrows(SacnParseException.class, () -> SacnPacketParser.parse(packet, packet.length));
    }

    private void buildsMulticastAddress() throws Exception {
        assertEquals("239.255.0.1", SacnMulticastAddress.forUniverse(1).getHostAddress());
        assertEquals("239.255.1.44", SacnMulticastAddress.forUniverse(300).getHostAddress());
    }

    private static void assertEquals(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected <" + expected + "> but got <" + actual + ">");
        }
    }

    private static void assertArrayEquals(byte[] expected, byte[] actual) {
        if (!Arrays.equals(expected, actual)) {
            throw new AssertionError("Expected <" + Arrays.toString(expected) + "> but got <" + Arrays.toString(actual) + ">");
        }
    }

    private static void assertTrue(boolean value) {
        if (!value) {
            throw new AssertionError("Expected true");
        }
    }

    private static void assertFalse(boolean value) {
        if (value) {
            throw new AssertionError("Expected false");
        }
    }

    private static void assertThrows(Class<? extends Throwable> type, ThrowingRunnable runnable) {
        try {
            runnable.run();
        } catch (Throwable throwable) {
            if (type.isInstance(throwable)) {
                return;
            }
            throw new AssertionError("Expected " + type.getSimpleName() + " but got " + throwable.getClass().getSimpleName(), throwable);
        }
        throw new AssertionError("Expected " + type.getSimpleName());
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    private static byte[] packet(int universe, int sequence, int options, byte[] dmx) {
        int propertyValueCount = dmx.length + 1;
        int length = 125 + propertyValueCount;
        byte[] packet = new byte[length];
        u16(packet, 0, 0x0010);
        u16(packet, 2, 0);
        byte[] identifier = new byte[]{'A', 'S', 'C', '-', 'E', '1', '.', '1', '7', 0, 0, 0};
        System.arraycopy(identifier, 0, packet, 4, identifier.length);
        flagsLength(packet, 16, length - 16);
        u32(packet, 18, 0x00000004L);
        uuid(packet, 22, CID);
        flagsLength(packet, 38, length - 38);
        u32(packet, 40, 0x00000002L);
        byte[] name = "JUnit Source".getBytes(StandardCharsets.UTF_8);
        System.arraycopy(name, 0, packet, 44, name.length);
        packet[108] = 100;
        u16(packet, 109, 0);
        packet[111] = (byte) sequence;
        packet[112] = (byte) options;
        u16(packet, 113, universe);
        flagsLength(packet, 115, length - 115);
        packet[117] = 0x02;
        packet[118] = (byte) 0xA1;
        u16(packet, 119, 0);
        u16(packet, 121, 1);
        u16(packet, 123, propertyValueCount);
        packet[125] = 0;
        System.arraycopy(dmx, 0, packet, 126, dmx.length);
        return packet;
    }

    private static void flagsLength(byte[] packet, int offset, int length) {
        u16(packet, offset, 0x7000 | length);
    }

    private static void uuid(byte[] packet, int offset, UUID uuid) {
        u64(packet, offset, uuid.getMostSignificantBits());
        u64(packet, offset + 8, uuid.getLeastSignificantBits());
    }

    private static void u64(byte[] packet, int offset, long value) {
        for (int index = 7; index >= 0; index--) {
            packet[offset + (7 - index)] = (byte) (value >>> (index * 8));
        }
    }

    private static void u32(byte[] packet, int offset, long value) {
        packet[offset] = (byte) (value >>> 24);
        packet[offset + 1] = (byte) (value >>> 16);
        packet[offset + 2] = (byte) (value >>> 8);
        packet[offset + 3] = (byte) value;
    }

    private static void u16(byte[] packet, int offset, int value) {
        packet[offset] = (byte) (value >>> 8);
        packet[offset + 1] = (byte) value;
    }
}
