package demo.hologram;

/**
 * What one page looks at, over time. The network sees each picture alone, so its answers flicker and their unit drifts. Here they
 * become steady: near is 1, far is 0, and a dot whose colour did not change keeps most of its depth.
 */
final class Scene {

    private final float[] near = new float[Depth.WIDTH * Depth.HEIGHT];
    private byte[] before;
    private float low;
    private float high;

    // tag::scene[]
    /** @param fresh a new scene: forget the old one */
    float[] steady(float[] depth, byte[] colours, boolean fresh) {
        boolean first = fresh || before == null;
        float least = Float.MAX_VALUE;
        float most = -Float.MAX_VALUE;
        for (float value : depth) {
            least = Math.min(least, value);
            most = Math.max(most, value);
        }
        low = first ? least : low + 0.1f * (least - low);
        high = first ? most : high + 0.1f * (most - high);
        float scale = 1 / Math.max(high - low, 1e-6f);
        for (int i = 0; i < near.length; i++) {
            float now = Math.clamp((depth[i] - low) * scale, 0, 1);
            if (first) {
                near[i] = now;
            } else {
                int change = 0;
                for (int c = 0; c < 3; c++) {
                    change += Math.abs((colours[3 * i + c] & 255) - (before[3 * i + c] & 255));
                }
                near[i] += Math.min(1, 0.25f + change / 60f) * (now - near[i]);
            }
        }
        before = colours;
        return near;
    }
    // end::scene[]
}
