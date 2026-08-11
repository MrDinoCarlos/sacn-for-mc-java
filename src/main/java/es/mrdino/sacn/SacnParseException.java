package es.mrdino.sacn;

/**
 * Thrown when an sACN / E1.31 UDP payload cannot be parsed as a supported DMX data packet.
 */
public class SacnParseException extends Exception {
    /**
     * Creates a parse exception with a human-readable message.
     *
     * @param message parse failure reason
     */
    public SacnParseException(String message) {
        super(message);
    }
}
