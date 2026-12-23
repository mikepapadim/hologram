# Hologram

Your webcam in 3D. One ordinary camera and no depth sensor: a neural network looks at each picture and says how far away everything is, and
the page turns that into 351,232 points that you can walk around. It works with videos, photos and paintings too.

It is all Java, in one process. The network is a vision transformer that somebody else trained in Python; here it runs in [jitNN](https://github.com/beestream-ai/jitNN), from its ONNX file. [TornadoVM](https://github.com/beehive-lab/TornadoVM) compiles the kernels for the GPU while the
program runs, and a [Quarkus](https://quarkus.io) server puts it on a page.

![A llama on the ice becomes a hologram, then a photo in space; then the Great Wave gets depth](media/hologram.gif)

[The same as a video](media/hologram.mp4)

## Run it

With [JBang](https://www.jbang.dev), without cloning anything:

```bash
jbang hologram@mikepapadim/hologram
```

Or from a clone:

```bash
git clone https://github.com/mikepapadim/hologram && cd hologram
jbang hologram
```

Then open http://localhost:8091. The first start downloads the network, 99 MB, to `~/.cache/hologram`; if it is interrupted, the next start continues. TornadoVM comes from Maven Central; there is no SDK to install.

You need Linux x86-64, an NVIDIA GPU and its driver, and the CUDA toolkit 12.6 or newer. JBang fetches JDK 25 if you do not have it.

**Mac:** the Metal driver for Apple silicon is included, but nobody has run this demo on a Mac yet.
[MAC_TESTING.md](MAC_TESTING.md) lists what is left to test.

`PORT` changes the port. The server listens on localhost only. Your pictures stay on your computer.

### Start faster with Leyden

```bash
./run.sh
```

The first run builds the demo and records an [AOT cache](https://openjdk.org/jeps/514). Later runs start from that cache. It needs
JDK 25 on the `PATH` or in `JAVA_HOME`. `./run.sh --plain` starts without the cache.

| Median of 5 starts, RTX 3070, JDK 25.0.2 | Without | With |
|---|---:|---:|
| The page answers | @PLAINPAGE@ | @AOTPAGE@ |
| The network is on the GPU | @PLAINGPU@ | @AOTGPU@ |

The page shows these times for its own start. The kernels are still compiled for the GPU at each start; the cache does not cover them.

## Try

1. **Drag** to look from the side, **scroll** to come closer. Left alone, it sways by itself.
2. **Press Camera** and lean towards it. Then drag **Hide the background** until only you are left.
3. **Drop a holiday photo** or a video on the page.
4. **Choose Distance**: red is near, blue is far.
5. **Open the paintings.** Nobody taught the network about Hokusai, but it knows that the wave is in front of the mountain.
6. **Show the code.**

## How it works

```
camera ─> 392 x 224 dots ─> network (jitNN) ─> how near each dot is ─> kept steady ─> WebSocket ─> points in WebGL
```

1. **The network** is [Depth Anything V2 Small](https://huggingface.co/depth-anything/Depth-Anything-V2-Small): 25 million weights,
   trained on millions of pictures. It gives 1 / distance in a unit that nobody knows, so near and far are right, but metres are not.
2. **jitNN reads the ONNX file**, records what the network does, and compiles it into one plan for the GPU. Every later picture replays that
   plan. A picture takes about @MS@ ms on an RTX 3070.
3. **One step was missing.** The network knows its places in the picture from a map of 37 x 37 squares, and resizes it in every run with a
   cubic filter that jitNN 0.3.0 does not have. [`Model`](src/main/java/demo/hologram/Model.java) does that in Java, once, and takes the step out of the network.
4. **It would flicker**, because the network sees each picture alone. [`Scene`](src/main/java/demo/hologram/Scene.java) keeps most of the
   depth where the colour did not change.
5. **The page** moves each dot to its distance. Where near meets far, the dots in between belong to neither and are left out. What the
   camera did not see stays black.

## Tests

`./mvnw package` runs them. They need the network, and download it if it is not there. One compares the GPU with plain Java.

## Pictures and license

- The network: Apache License 2.0, in the [ONNX version of the onnx-community](https://huggingface.co/onnx-community/depth-anything-v2-small). It is downloaded, not part of this repository.
- The llama: 15 seconds of [Caminandes 3: Llamigos](https://studio.blender.org/films/caminandes-3/), © Blender Foundation, [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), cut and made smaller.
- *Under the Wave off Kanagawa* by Hokusai and *The Starry Night* by Van Gogh are in the public domain; the pictures are from Wikimedia Commons, cropped.
- The code: [Apache License 2.0](LICENSE).

See also [Finish My Doodle](https://github.com/mikepapadim/finish-my-doodle): a network that finishes your drawings.
