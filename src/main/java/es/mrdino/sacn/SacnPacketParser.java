package es.mrdino.sacn;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

/**
 * Parser for sACN / ANSI E1.31 DMX data packets.
 */
public final class SacnPacketParser {
    /**
     * Default UDP port assigned to sACN / E1.31.
     */
    public static final int DEFAULT_PORT = 5568;

    private static final int MIN_PACKET_LENGTH = 126;
    private static final byte[] ACN_IDENTIFIER = new byte[]{
            'A', 'S', 'C', '-', 'E', '1', '.', '1', '7', 0, 0, 0
    };
    private static final long VECTOR_ROOT_E131_DATA = 0x00000004L;
    private static final long VECTOR_E131_DATA_PACKET = 0x00000002L;
    private static final int VECTOR_DMP_SET_PROPERTY = 0x02;
    private static final int ADDRESS_DATA_TYPE_DMX = 0xA1;

    private SacnPacketParser() {
    }

    /**
     * Attempts to parse packet bytes without throwing parse exceptions.
     *
     * @param data byte array containing a UDP payload
     * @param length number of valid bytes in {@code data}
     * @return the parsed packet, or empty if parsing fails
     */
    public static Optional<SacnPacket> tryParse(byte[] data, int length) {
        try {
            return Optional.of(parse(data, length));
        } catch (SacnParseException exception) {
            return Optional.empty();
        }
    }

    /**
     * Parses an sACN / E1.31 DMX data packet.
     *
     * @param data byte array containing a UDP payload
     * @param length number of valid bytes in {@code data}
     * @return parsed packet data
     * @throws SacnParseException if the payload is not a supported E1.31 DMX data packet
     */
    public static SacnPacket parse(byte[] data, int length) throws SacnParseException {
        if (data == null) {
            throw new SacnParseException("packet cannot be null");
        }
        if (length < MIN_PACKET_LENGTH || length > data.length) {
            throw new SacnParseException("packet length is invalid: " + length);
        }
        requireU16(data, length, 0, 0x0010, "preamble size");
        requireU16(data, length, 2, 0x0000, "postamble size");
        if (!matchesIdentifier(data, length)) {
            throw new SacnParseException("ACN packet identifier does not match");
        }

        validateFlagsAndLength(data, length, 16, "root");
        requireU32(data, length, 18, VECTOR_ROOT_E131_DATA, "root vector");
        UUID cid = uuid(data, length, 22);

        validateFlagsAndLength(data, length, 38, "framing");
        requireU32(data, length, 40, VECTOR_E131_DATA_PACKET, "framing vector");
        String sourceName = sourceName(data, length, 44, 64);
        int priority = u8(data, length, 108);
        if (priority > 200) {
            throw new SacnParseException("priority out of range: " + priority);
        }
        int synchronizationAddress = u16(data, length, 109);
        int sequenceNumber = u8(data, length, 111);
        int options = u8(data, length, 112);
        int universe = u16(data, length, 113);
        if (!SacnMulticastAddress.isValidUniverse(universe)) {
            throw new SacnParseException("universe out of range: " + universe);
        }

        validateFlagsAndLength(data, length, 115, "dmp");
        requireU8(data, length, 117, VECTOR_DMP_SET_PROPERTY, "DMP vector");
        requireU8(data, length, 118, ADDRESS_DATA_TYPE_DMX, "DMP address/data type");
        requireU16(data, length, 119, 0x0000, "DMP first property address");
        requireU16(data, length, 121, 0x0001, "DMP address increment");
        int propertyValueCount = u16(data, length, 123);
        if (propertyValueCount < 1 || propertyValueCount > SacnPacket.MAX_DMX_SLOTS + 1) {
            throw new SacnParseException("DMP property value count out of range: " + propertyValueCount);
        }
        int propertyValuesOffset = 125;
        if (propertyValuesOffset + propertyValueCount > length) {
            throw new SacnParseException("DMP property values exceed packet length");
        }
        int startCode = u8(data, length, propertyValuesOffset);
        byte[] dmxData = Arrays.copyOfRange(data, propertyValuesOffset + 1, propertyValuesOffset + propertyValueCount);

        return new SacnPacket(
                cid,
                sourceName,
                priority,
                synchronizationAddress,
                sequenceNumber,
                options,
                universe,
                startCode,
                dmxData
        );
    }

    private static void validateFlagsAndLength(byte[] data, int packetLength, int offset, String layer) throws SacnParseException {
        int raw = u16(data, packetLength, offset);
        if ((raw & 0xF000) != 0x7000) {
            throw new SacnParseException(layer + " flags are invalid");
        }
        int pduLength = raw & 0x0FFF;
        if (pduLength < 2 || offset + pduLength > packetLength) {
            throw new SacnParseException(layer + " length exceeds packet length");
        }
    }

    private static boolean matchesIdentifier(byte[] data, int packetLength) {
        if (packetLength < 16) {
            return false;
        }
        for (int index = 0; index < ACN_IDENTIFIER.length; index++) {
            if (data[4 + index] != ACN_IDENTIFIER[index]) {
                return false;
            }
        }
        return true;
    }

    private static String sourceName(byte[] data, int packetLength, int offset, int maxLength) throws SacnParseException {
        checkRange(packetLength, offset, maxLength);
        int end = offset;
        int limit = offset + maxLength;
        while (end < limit && data[end] != 0) {
            end++;
        }
        return new String(data, offset, end - offset, StandardCharsets.UTF_8).trim();
    }

    private static UUID uuid(byte[] data, int packetLength, int offset) throws SacnParseException {
        long most = u64(data, packetLength, offset);
        long least = u64(data, packetLength, offset + 8);
        return new UUID(most, least);
    }

    private static long u64(byte[] data, int packetLength, int offset) throws SacnParseException {
        checkRange(packetLength, offset, 8);
        return ((long) u8(data, packetLength, offset) << 56)
                | ((long) u8(data, packetLength, offset + 1) << 48)
                | ((long) u8(data, packetLength, offset + 2) << 40)
                | ((long) u8(data, packetLength, offset + 3) << 32)
                | ((long) u8(data, packetLength, offset + 4) << 24)
                | ((long) u8(data, packetLength, offset + 5) << 16)
                | ((long) u8(data, packetLength, offset + 6) << 8)
                | (long) u8(data, packetLength, offset + 7);
    }

    private static long u32(byte[] data, int packetLength, int offset) throws SacnParseException {
        checkRange(packetLength, offset, 4);
        return ((long) u8(data, packetLength, offset) << 24)
                | ((long) u8(data, packetLength, offset + 1) << 16)
                | ((long) u8(data, packetLength, offset + 2) << 8)
                | (long) u8(data, packetLength, offset + 3);
    }

    private static int u16(byte[] data, int packetLength, int offset) throws SacnParseException {
        checkRange(packetLength, offset, 2);
        return (u8(data, packetLength, offset) << 8) | u8(data, packetLength, offset + 1);
    }

    private static int u8(byte[] data, int packetLength, int offset) throws SacnParseException {
        checkRange(packetLength, offset, 1);
        return Byte.toUnsignedInt(data[offset]);
    }

    private static void requireU32(byte[] data, int packetLength, int offset, long expected, String field) throws SacnParseException {
        long actual = u32(data, packetLength, offset);
        if (actual != expected) {
            throw new SacnParseException(field + " mismatch: " + actual);
        }
    }

    private static void requireU16(byte[] data, int packetLength, int offset, int expected, String field) throws SacnParseException {
        int actual = u16(data, packetLength, offset);
        if (actual != expected) {
            throw new SacnParseException(field + " mismatch: " + actual);
        }
    }

    private static void requireU8(byte[] data, int packetLength, int offset, int expected, String field) throws SacnParseException {
        int actual = u8(data, packetLength, offset);
        if (actual != expected) {
            throw new SacnParseException(field + " mismatch: " + actual);
        }
    }

    private static void checkRange(int packetLength, int offset, int count) throws SacnParseException {
        if (offset < 0 || count < 0 || offset + count > packetLength) {
            throw new SacnParseException("packet ended before offset " + offset);
        }
    }
}
