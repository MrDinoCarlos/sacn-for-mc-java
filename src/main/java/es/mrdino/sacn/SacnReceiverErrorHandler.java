package es.mrdino.sacn;

/**
 * Receives non-fatal errors raised by {@link SacnReceiver}.
 */
@FunctionalInterface
public interface SacnReceiverErrorHandler {
    /**
     * Called when packet parsing, socket IO, or multicast subscription reports an error.
     *
     * @param exception the reported exception
     */
    void onError(Exception exception);
}
