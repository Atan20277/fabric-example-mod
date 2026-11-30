package com.example.grasslite;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL43;
import org.lwjgl.opengl.GLCapabilities;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * GrassLite — a deliberately empty stand-in for Grassier Grass.
 *
 * It renders no grass at all. Every frame it only:
 *   1) dispatches a 1-invocation compute shader into an SSBO and issues a
 *      memory barrier (mirrors the "wind buffer" compute step), and
 *   2) issues one real glDrawArrays call through its own tiny shader
 *      program, with the vertex shader pushing the point outside the clip
 *      volume so nothing is ever actually drawn on screen.
 *
 * Both steps can be toggled live with keybinds so you can test the four
 * combinations (neither / compute only / draw only / both) against the
 * MobileGlues bug without rebuilding each time.
 *
 * Default keys: [ toggles compute, ] toggles the draw call.
 * State changes are printed to chat and to the log.
 */
public class GrassLiteClient implements ClientModInitializer {

    private static final Logger LOGGER = LoggerFactory.getLogger("grasslite");

    private static final String COMPUTE_SRC = """
            #version 430
            layout(local_size_x = 1) in;
            layout(std430, binding = 0) buffer WindBuffer {
                float data[];
            };
            void main() {
                data[0] = data[0] + 0.01;
            }
            """;

    private static final String VERTEX_SRC = """
            #version 150
            void main() {
                // Pushed outside the clip volume on purpose: this is a real
                // draw call that goes through the whole pipeline, it just
                // never rasterizes a visible fragment.
                gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
            }
            """;

    private static final String FRAGMENT_SRC = """
            #version 150
            out vec4 fragColor;
            void main() {
                fragColor = vec4(1.0);
            }
            """;

    private boolean computeEnabled = true;
    private boolean drawEnabled = true;

    private boolean glInitialized = false;
    private int computeProgram;
    private int ssbo;
    private int drawProgram;
    private int vao;

    private KeyBinding toggleComputeKey;
    private KeyBinding toggleDrawKey;

    @Override
    public void onInitializeClient() {
        toggleComputeKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.grasslite.toggle_compute",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_LEFT_BRACKET,
                "category.grasslite"));

        toggleDrawKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.grasslite.toggle_draw",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_BRACKET,
                "category.grasslite"));

        ClientTickEvents.END_CLIENT_TICK.register(this::handleKeys);
        WorldRenderEvents.BEFORE_ENTITIES.register(this::onWorldRender);

        LOGGER.info("[grasslite] loaded. [ toggles compute, ] toggles the draw call.");
    }

    private void handleKeys(MinecraftClient client) {
        while (toggleComputeKey.wasPressed()) {
            computeEnabled = !computeEnabled;
            announce("compute dispatch: " + (computeEnabled ? "ON" : "off"));
        }
        while (toggleDrawKey.wasPressed()) {
            drawEnabled = !drawEnabled;
            announce("draw call: " + (drawEnabled ? "ON" : "off"));
        }
    }

    private void announce(String msg) {
        LOGGER.info("[grasslite] {}", msg);
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) {
            client.player.sendMessage(Text.literal("[grasslite] " + msg), false);
        }
    }

    private void onWorldRender(net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext context) {
        if (!glInitialized) {
            initGl();
            glInitialized = true;
        }
        if (computeEnabled) {
            dispatchCompute();
        }
        if (drawEnabled) {
            drawInvisiblePoint();
        }
    }

    private void initGl() {
        logCaps();
        computeProgram = linkProgram(compile(GL43.GL_COMPUTE_SHADER, COMPUTE_SRC));

        ssbo = GL15.glGenBuffers();
        GL43.glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, ssbo);
        GL43.glBufferData(GL43.GL_SHADER_STORAGE_BUFFER, new float[]{0.0f}, GL15.GL_DYNAMIC_DRAW);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, 0, ssbo);
        GL43.glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);

        drawProgram = linkProgram(
                compile(GL20.GL_VERTEX_SHADER, VERTEX_SRC),
                compile(GL20.GL_FRAGMENT_SHADER, FRAGMENT_SRC));

        vao = GL30.glGenVertexArrays();
    }

    private void logCaps() {
        String version = org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_VERSION);
        GLCapabilities caps = GL.getCapabilities();
        LOGGER.info("[grasslite] GL caps: GL_VERSION={} GL43={} ARB_compute_shader={} ARB_shader_storage_buffer_object={}",
                version, caps.OpenGL43, caps.GL_ARB_compute_shader, caps.GL_ARB_shader_storage_buffer_object);
    }

    private void dispatchCompute() {
        GL20.glUseProgram(computeProgram);
        GL43.glDispatchCompute(1, 1, 1);
        GL43.glMemoryBarrier(GL43.GL_SHADER_STORAGE_BARRIER_BIT);
        GL20.glUseProgram(0);
    }

    private void drawInvisiblePoint() {
        GL20.glUseProgram(drawProgram);
        GL30.glBindVertexArray(vao);
        org.lwjgl.opengl.GL11.glDrawArrays(org.lwjgl.opengl.GL11.GL_POINTS, 0, 1);
        GL30.glBindVertexArray(0);
        GL20.glUseProgram(0);
    }

    private int compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) {
            String log = GL20.glGetShaderInfoLog(shader);
            LOGGER.error("[grasslite] shader compile failed: {}", log);
        }
        return shader;
    }

    private int linkProgram(int... shaders) {
        int program = GL20.glCreateProgram();
        for (int shader : shaders) {
            GL20.glAttachShader(program, shader);
        }
        GL20.glLinkProgram(program);
        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) {
            String log = GL20.glGetProgramInfoLog(program);
            LOGGER.error("[grasslite] program link failed: {}", log);
        }
        for (int shader : shaders) {
            GL20.glDeleteShader(shader);
        }
        return program;
    }
}
