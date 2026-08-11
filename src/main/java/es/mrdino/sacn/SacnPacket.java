package es.mrdino.sacn;

import java.util.Arrays;
import java.util.UUID;

/**
 * Parsed sACN / E1.31 DMX data packet.
 *
 * @param cid synchronization source identifier from the root layer
 * @param sourceName sender-provided source name
 * @param priority E1.31 framing priority
 * @param synchronizationAddress synchronization universe address
 * @param sequenceNumber packet sequence number
 * @param options E1.31 framing options bit field
 * @param universe destination universe
 * @param startCode DMX start code
 * @param dmxData DMX slot values excluding the start code
 */
public record SacnPacket(
        UUID cid,
        String sourceName,
        int priority,
        int synchronizationAddress,
        int sequenceNumber,
        int options,
        int universe,
        int startCode,
        byte[] dmxData
) {
    /**
     * Maximum number of DMX slots in one E1.31 data packet.
     */
    public static final int MAX_DMX_SLOTS = 512;

    /**
     * Creates a packet model and defensively copies mutable data.
     *
     * @param cid synchronization source identifier from the root layer
     * @param sourceName sender-provided source name
     * @param priority E1.31 framing priority
     * @param synchronizationAddress synchronization universe address
     * @param sequenceNumber packet sequence number
     * @param options E1.31 framing options bit field
     * @param universe destination universe
     * @param startCode DMX start code
     * @param dmxData DMX slot values excluding the start code
     */
    public SacnPacket {
        if (cid == null) {
            throw new IllegalArgumentException("cid cannot be null");
        }
        sourceName = sourceName == null ? "" : sourceName;
        dmxData = dmxData == null ? new byte[0] : Arrays.copyOf(dmxData, dmxData.length);
    }

    /**
     * Returns a defensive copy of the DMX slot data.
     *
     * @return DMX slot values excluding the start code
     */
    @Override
    public byte[] dmxData() {
        return Arrays.copyOf(dmxData, dmxData.length);
    }

    /**
     * Checks the E1.31 preview data option flag.
     *
     * @return true when the packet is marked as preview data
     */
    public boolean previewData() {
        return (options & 0x80) != 0;
    }

    /**
     * Checks the E1.31 stream terminated option flag.
     *
     * @return true when the sender marked the stream as terminated
     */
    public boolean streamTerminated() {
        return (options & 0x40) != 0;
    }

    /**
     * Checks the E1.31 force synchronization option flag.
     *
     * @return true when the sender requests forced synchronization
     */
    public boolean forceSynchronization() {
        return (options & 0x20) != 0;
    }

    /**
     * Checks whether this packet uses the standard DMX start code.
     *
     * @return true when {@link #startCode()} is zero
     */
    public boolean isDmxStartCode() {
        return startCode == 0;
    }
}
