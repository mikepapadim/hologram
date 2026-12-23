///usr/bin/env -S -u TORNADOVM_HOME jbang "$0" "$@" ; exit $?
//JAVA 25+
//DESCRIPTION Your webcam in 3D: a neural network in Java on the GPU sees how far away everything is. Quarkus, jitNN, TornadoVM
//DEPS io.quarkus:quarkus-bom:4.0.1@pom
//DEPS io.quarkus:quarkus-rest-jackson
//DEPS io.quarkus:quarkus-websockets-next
//DEPS ai.beestream:jitnn-onnx:0.3.0
//DEPS io.github.beehive-lab:tornado-api:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tornado-runtime:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tornado-drivers-cuda:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tornado-drivers-metal:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tornado-cublas:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tornado-cudnn:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tornado-mlx:8.3.1-jdk22plus
//SOURCES src/main/java/demo/hologram/Depth.java
//SOURCES src/main/java/demo/hologram/Main.java
//SOURCES src/main/java/demo/hologram/Model.java
//SOURCES src/main/java/demo/hologram/Scene.java
//SOURCES src/main/java/demo/hologram/Start.java
//SOURCES src/main/java/demo/hologram/Studio.java
//SOURCES src/main/java/demo/hologram/StudioApi.java
//SOURCES src/main/java/demo/hologram/StudioSocket.java
//FILES META-INF/resources/app.js=src/main/resources/META-INF/resources/app.js
//FILES META-INF/resources/index.html=src/main/resources/META-INF/resources/index.html
//FILES META-INF/resources/pictures/llama.jpg=src/main/resources/META-INF/resources/pictures/llama.jpg
//FILES META-INF/resources/pictures/llama.mp4=src/main/resources/META-INF/resources/pictures/llama.mp4
//FILES META-INF/resources/pictures/night.jpg=src/main/resources/META-INF/resources/pictures/night.jpg
//FILES META-INF/resources/pictures/wave.jpg=src/main/resources/META-INF/resources/pictures/wave.jpg
//FILES META-INF/resources/style.css=src/main/resources/META-INF/resources/style.css
//FILES application.properties=src/main/resources/application.properties
//FILES code/Depth.java=src/main/java/demo/hologram/Depth.java
//FILES code/Model.java=src/main/java/demo/hologram/Model.java
//FILES code/Scene.java=src/main/java/demo/hologram/Scene.java
//COMPILE_OPTIONS -parameters
//RUNTIME_OPTIONS --enable-native-access=ALL-UNNAMED -XX:MaxDirectMemorySize=16g
