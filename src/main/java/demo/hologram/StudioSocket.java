package demo.hologram;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import io.quarkus.websockets.next.OnBinaryMessage;
import io.quarkus.websockets.next.OnClose;
import io.quarkus.websockets.next.OnOpen;
import io.quarkus.websockets.next.WebSocket;
import io.quarkus.websockets.next.WebSocketConnection;
import io.vertx.core.buffer.Buffer;
import jakarta.inject.Inject;

/** Pictures in, depth out. Each page has a scene of its own. */
@WebSocket(path = "/depth")
public class StudioSocket {

    private static final Map<String, Scene> SCENES = new ConcurrentHashMap<>();

    @Inject
    Studio studio;

    @OnOpen
    void open(WebSocketConnection page) {
        SCENES.put(page.id(), new Scene());
    }

    @OnClose
    void close(WebSocketConnection page) {
        SCENES.remove(page.id());
    }

    @OnBinaryMessage
    void look(Buffer picture, WebSocketConnection page) {
        var scene = SCENES.get(page.id());
        if (scene != null) {
            studio.ask(picture.getBytes(), scene, answer -> page.sendBinary(Buffer.buffer(answer)).subscribe().with(done -> { }, failed -> { }));
        }
    }
}
