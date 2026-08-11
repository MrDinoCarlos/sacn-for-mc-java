package es.mrdino.sacn;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * Utility methods for working with standard sACN multicast universe addresses.
 */
public final class SacnMulticastAddress {
    /**
     * Lowest valid E1.31 universe number.
     */
    public static final int MIN_UNIVERSE = 1;

    /**
     * Highest valid E1.31 universe number.
     */
    public static final int MAX_UNIVERSE = 63999;

    private SacnMulticastAddress() {
    }

    /**
     * Returns the standard multicast group address for an E1.31 universe.
     *
     * @param universe the E1.31 universe number
     * @return multicast address in the 239.255.x.y range
     * @throws UnknownHostException if the generated address cannot be resolved
     * @throws IllegalArgumentException if the universe is outside the valid E1.31 range
     */
    public static InetAddress forUniverse(int universe) throws UnknownHostException {
        validateUniverse(universe);
        int high = (universe >> 8) & 0xFF;
        int low = universe & 0xFF;
        return InetAddress.getByName("239.255." + high + "." + low);
    }

    /**
     * Checks whether a universe number is valid for E1.31.
     *
     * @param universe the universe number to validate
     * @return true when the universe is between {@link #MIN_UNIVERSE} and {@link #MAX_UNIVERSE}
     */
    public static boolean isValidUniverse(int universe) {
        return universe >= MIN_UNIVERSE && universe <= MAX_UNIVERSE;
    }

    /**
     * Validates an E1.31 universe number.
     *
     * @param universe the universe number to validate
     * @throws IllegalArgumentException if the universe is outside the valid E1.31 range
     */
    public static void validateUniverse(int universe) {
        if (!isValidUniverse(universe)) {
            throw new IllegalArgumentException("sACN universe must be between 1 and 63999: " + universe);
        }
    }
}
