package dev.ss05.halley.client.jumbo;

/**
 * The round bald spot JuMBO's REPEL and Proxima CME leave in the clouds.
 *
 * <p>On Fabric 1.21.11 vanilla clouds are rendered through the 1.21.11 cloud renderer pipeline without a per-cell
 * cloud-push mixin, so this branch keeps the packet receiver and state API as a clean no-op (documented in the
 * 2.0.0 release notes for Fabric 1.21.11).
 */
public final class BaldClouds {
    private BaldClouds() {
    }

    public static void received(String dim, double x, double z, double r, int ageTicks) {
    }

    public static void clear() {
    }
}
