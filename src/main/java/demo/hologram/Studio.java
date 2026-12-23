package demo.hologram;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import ai.beestream.jitnn.Backend;
import ai.beestream.jitnn.JitnnRuntime;
import io.quarkus.runtime.ShutdownEvent;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import org.jboss.logging.Logger;

/** One thread that asks the network about the pictures of all pages, one after the other. */
@ApplicationScoped
public class Studio {

    private static final Logger LOG = Logger.getLogger("Depth");
    static final int HEAD = 8; // bytes before the colours: the number of the picture, and 1 for a new scene

    /** @param downloaded part of the network that is here, from 0 to 1 @param millis for one picture */
    public record Status(boolean ready, String problem, String device, double downloaded, double millis) {
    }

    private record Question(byte[] picture, Scene scene, Consumer<byte[]> answer) {
    }

    /** A page asks again when it has its answer, so more than this many are waiting only if there are many pages. */
    private final ArrayBlockingQueue<Question> questions = new ArrayBlockingQueue<>(32);
    private volatile Status status = new Status(false, "", "", 0, 0);
    private volatile long gpuMillis;
    private volatile boolean open = true;
    private Thread eye;

    void start(@Observes StartupEvent event) {
        eye = Thread.ofPlatform().name("depth").daemon().start(() -> {
            try {
                work();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Throwable e) { // TornadoVM reports a missing GPU as an Error
                LOG.error("the network has stopped", e);
                status = new Status(false, String.valueOf(e.getMessage()), "", 0, 0);
            }
        });
    }

    void stop(@Observes ShutdownEvent event) throws InterruptedException {
        open = false;
        if (eye != null) {
            eye.join(2000);
        }
    }

    private void work() throws Exception {
        var model = Model.download(part -> status = new Status(false, "", "", part, 0));
        status = new Status(false, "", "", 1, 0);
        long begin = System.nanoTime();
        try (var depth = new Depth(model)) {
            depth.look(new byte[3 * Depth.WIDTH * Depth.HEIGHT]); // compiles the network for the GPU; later pictures replay it
            String device = JitnnRuntime.backend() != Backend.TORNADO ? "CPU, slowly: jitNN found no GPU" : JitnnRuntime.onMetal() ? "GPU (Metal)" : JitnnRuntime.onCuda() ? "GPU (CUDA)" : "GPU";
            gpuMillis = Start.millis();
            LOG.infof("the network is on the %s after %d ms", device, (System.nanoTime() - begin) / 1_000_000);
            status = new Status(true, "", device, 1, 0);
            double millis = 0;
            while (open) {
                var question = questions.poll(200, TimeUnit.MILLISECONDS);
                if (question == null) {
                    continue;
                }
                var picture = ByteBuffer.wrap(question.picture).order(ByteOrder.LITTLE_ENDIAN);
                int number = picture.getInt();
                boolean fresh = picture.getInt() == 1;
                var colours = new byte[picture.remaining()];
                picture.get(colours);
                long start = System.nanoTime();
                float[] seen = depth.look(colours);
                double took = (System.nanoTime() - start) / 1e6;
                millis = millis == 0 || took > 10 * millis ? took : millis + 0.1 * (took - millis);
                byte[] answer = answer(number, question.scene.steady(seen, colours, fresh));
                try {
                    question.answer.accept(answer);
                } catch (RuntimeException e) { // that page has gone; the others stay
                    LOG.debug("nobody waits for this answer", e);
                }
                status = new Status(true, "", device, 1, millis);
            }
        }
    }

    /** The number of the picture, then two bytes for each dot: half precision is what the page's own GPU likes. */
    private static byte[] answer(int number, float[] near) {
        var answer = ByteBuffer.allocate(4 + 2 * near.length).order(ByteOrder.LITTLE_ENDIAN).putInt(number);
        for (float value : near) {
            answer.putShort(Float.floatToFloat16(value));
        }
        return answer.array();
    }

    /** @return false if the picture was not taken: it has the wrong size, or too many are waiting */
    boolean ask(byte[] picture, Scene scene, Consumer<byte[]> answer) {
        return picture.length == HEAD + 3 * Depth.WIDTH * Depth.HEIGHT && questions.offer(new Question(picture, scene, answer));
    }

    /** From the start of the JVM to the first result of the network; 0 until then. */
    long gpuMillis() {
        return gpuMillis;
    }

    Status status() {
        return status;
    }
}
