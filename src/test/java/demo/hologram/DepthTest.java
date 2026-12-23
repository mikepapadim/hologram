package demo.hologram;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.SplittableRandom;

import javax.imageio.ImageIO;

import ai.beestream.jitnn.Backend;
import ai.beestream.jitnn.JitnnRuntime;
import ai.beestream.jitnn.onnx.OnnxModel;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Runs where the demo runs: on the GPU if there is one. Downloads the network if it is not there. */
class DepthTest {

    private static Path model;

    @BeforeAll
    static void download() throws Exception {
        model = Model.download(part -> { });
    }

    private static byte[] picture(int width, int height) throws IOException {
        try (var in = DepthTest.class.getResourceAsStream("/META-INF/resources/pictures/llama.jpg")) {
            var small = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            var pen = small.createGraphics();
            pen.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            pen.drawImage(ImageIO.read(in), 0, 0, width, height, null);
            pen.dispose();
            var bytes = new byte[3 * width * height];
            for (int i = 0; i < width * height; i++) {
                int colour = small.getRGB(i % width, i / width);
                for (int c = 0; c < 3; c++) {
                    bytes[3 * i + c] = (byte) (colour >> 16 - 8 * c);
                }
            }
            return bytes;
        }
    }

    @Test
    void theLlamaIsNearerThanTheMountains() throws IOException {
        try (var depth = new Depth(model)) {
            byte[] colours = picture(Depth.WIDTH, Depth.HEIGHT);
            float[] near = depth.look(colours);
            double llama = 0;
            double sky = 0;
            int brown = 0;
            for (int i = 0; i < near.length; i++) {
                int red = colours[3 * i] & 255;
                int blue = colours[3 * i + 2] & 255;
                int x = i % Depth.WIDTH;
                if (red > blue + 90 && x > Depth.WIDTH / 4 && x < 3 * Depth.WIDTH / 4) { // its fur
                    llama += near[i];
                    brown++;
                } else if (i / Depth.WIDTH < Depth.HEIGHT / 8) {
                    sky += near[i] / (Depth.WIDTH * (Depth.HEIGHT / 8));
                }
            }
            llama /= brown;
            System.out.printf("%d dots of llama at %.2f, the sky at %.2f%n", brown, llama, sky);
            assertTrue(brown > 500 && llama > 3 * sky + 0.5, "llama " + llama + ", sky " + sky);
        }
    }

    @Test
    void theGpuAgreesWithPlainJava() throws IOException {
        int width = 6 * Model.PATCH; // small, for plain Java takes its time
        int height = 4 * Model.PATCH;
        byte[] colours = picture(width, height);
        float[] here = look(colours, width, height);
        float[] plain = JitnnRuntime.with(Backend.REFERENCE, () -> {
            try {
                return look(colours, width, height);
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
        float most = 0;
        for (float value : plain) {
            most = Math.max(most, value);
        }
        assertArrayEquals(plain, here, 0.005f * most);
    }

    private static float[] look(byte[] colours, int width, int height) throws IOException {
        try (var depth = new Depth(model, width, height)) {
            return depth.look(colours);
        }
    }

    /** In the size that the network learned with, its map of places must stay as it is. */
    @Test
    void fittingToTheSameSizeChangesNothing() throws IOException {
        var before = OnnxModel.load(model);
        var resize = before.graph().nodes().stream().filter(node -> node.attrString("mode", "").equals("cubic")).findFirst().orElseThrow();
        var after = Model.fit(before, 37 * Model.PATCH, 37 * Model.PATCH);
        assertArrayEquals(before.graph().initializers().get(resize.input(0)).floats(), after.graph().initializers().get(resize.outputs().getFirst()).floats(), 1e-6f);
        assertEquals(before.graph().nodes().size() - 1, after.graph().nodes().size());
    }

    @Test
    void aStillSceneGetsSteadyAndANewOneStartsOver() {
        var random = new SplittableRandom(1);
        var scene = new Scene();
        var colours = new byte[3 * Depth.WIDTH * Depth.HEIGHT];
        var depth = new float[Depth.WIDTH * Depth.HEIGHT];
        double noise = 0;
        double left = 0;
        for (int frame = 0; frame < 30; frame++) {
            noise = left = 0;
            for (int i = 0; i < depth.length; i++) {
                float real = (i % Depth.WIDTH) / (float) Depth.WIDTH;
                depth[i] = real * 10 + (float) random.nextGaussian(0, 0.2);
                depth[i] = Math.clamp(depth[i], 0, 10);
            }
            depth[0] = 0;
            depth[1] = 10;
            float[] near = scene.steady(depth, colours, false);
            for (int i = 2; i < depth.length; i++) {
                float real = (i % Depth.WIDTH) / (float) Depth.WIDTH;
                noise += Math.abs(depth[i] / 10 - real) / depth.length;
                left += Math.abs(near[i] - real) / depth.length;
            }
        }
        assertTrue(left < 0.6 * noise, left + " of " + noise);
        java.util.Arrays.fill(depth, 5);
        depth[0] = 0;
        depth[1] = 10;
        assertEquals(0.5f, scene.steady(depth, colours, true)[1000], 1e-6f);
    }
}
