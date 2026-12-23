package demo.hologram;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

import ai.beestream.jitnn.Grad;
import ai.beestream.jitnn.Tensor;
import ai.beestream.jitnn.onnx.OnnxModel;
import ai.beestream.jitnn.onnx.OnnxSession;

/** Says how near everything in a picture is. Belongs to one thread: jitNN records what a thread computes. */
final class Depth implements AutoCloseable {

    static final int WIDTH = 392;
    static final int HEIGHT = 224;
    private static final float[] MEAN = {0.485f, 0.456f, 0.406f}; // of the pictures that the network learned from
    private static final float[] SPREAD = {0.229f, 0.224f, 0.225f};

    private final int width;
    private final int height;
    private final OnnxSession network;

    Depth(Path model) throws IOException {
        this(model, WIDTH, HEIGHT);
    }

    /** @param width in dots, 14 or a multiple of it, and so is the height */
    Depth(Path model, int width, int height) throws IOException {
        this.width = width;
        this.height = height;
        network = OnnxSession.of(Model.fit(OnnxModel.load(model), width, height), true);
    }

    // tag::depth[]
    /**
     * @param colours red, green and blue of each dot, a byte each
     * @return for each dot how near it is: 1 / distance, in a unit that nobody knows
     */
    float[] look(byte[] colours) {
        int dots = width * height;
        var planes = new float[3 * dots];
        for (int i = 0; i < dots; i++) {
            for (int c = 0; c < 3; c++) {
                planes[c * dots + i] = ((colours[3 * i + c] & 255) / 255f - MEAN[c]) / SPREAD[c];
            }
        }
        return Grad.inference(() -> {
            Tensor picture = Tensor.of(planes, 1, 3, height, width);
            return network.run(Map.of("pixel_values", picture)).get("predicted_depth");
        }).toFloatArray(); // now it all runs, as one GPU plan
    }
    // end::depth[]

    @Override
    public void close() {
        network.close();
    }
}
