package kotori.gfx;

import android.opengl.GLES30;
import android.util.Log;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;

/**
 * Native Android OpenGL ES 3.0 backend for kotori.gfx.GLGraphics (Kotori KGL).
 * Direct 1:1 Java port of the verified WebGL2 pipeline (archive/web-port:web/webgl.js).
 */
public final class GLAndroid {
    private static final String TAG = "GLAndroid";

    private static final String VS =
            "#version 300 es\n"
            + "layout(location=0) in vec3 aPos;\n"
            + "layout(location=1) in vec4 aCol;\n"
            + "layout(location=2) in vec2 aUV;\n"
            + "uniform mat4 uMVP;\n"
            + "out vec4 vCol;\n"
            + "out vec2 vUV;\n"
            + "void main(){ gl_Position = uMVP * vec4(aPos, 1.0); vCol = aCol; vUV = aUV; }\n";

    private static final String FS =
            "#version 300 es\n"
            + "precision mediump float;\n"
            + "in vec4 vCol;\n"
            + "in vec2 vUV;\n"
            + "uniform sampler2D uTex;\n"
            + "uniform int uUseTex;\n"
            + "uniform int uAlphaTest;\n"
            + "uniform int uAlphaFunc;\n"
            + "uniform float uAlphaRef;\n"
            + "out vec4 o;\n"
            + "void main(){\n"
            + "  vec4 c = vCol;\n"
            + "  if (uUseTex == 1) c *= texture(uTex, vUV);\n"
            + "  if (uAlphaTest == 1) {\n"
            + "    float a = c.a; bool pass = true;\n"
            + "    if (uAlphaFunc == 516) pass = a > uAlphaRef;\n"
            + "    else if (uAlphaFunc == 518) pass = a >= uAlphaRef;\n"
            + "    else if (uAlphaFunc == 517) pass = a < uAlphaRef;\n"
            + "    else if (uAlphaFunc == 514) pass = a <= uAlphaRef;\n"
            + "    else if (uAlphaFunc == 513) pass = false;\n"
            + "    else if (uAlphaFunc == 515) pass = a == uAlphaRef;\n"
            + "    else if (uAlphaFunc == 519) pass = a != uAlphaRef;\n"
            + "    if (!pass) discard;\n"
            + "  }\n"
            + "  o = c;\n"
            + "}\n";

    private static final class TexEntry {
        final int glTex;
        int w, h;
        int mag = GLES30.GL_LINEAR;
        int min = GLES30.GL_LINEAR;
        int wrapS = GLES30.GL_REPEAT;
        int wrapT = GLES30.GL_REPEAT;
        boolean loaded;

        TexEntry(int glTex) {
            this.glTex = glTex;
        }
    }

    private static final class AttribState {
        float[] color;
        float[] uv;
        boolean blendEnabled, depthMask, depthTest, stencilTest, alphaTest, tex2d, cull;
        int blendMode, alphaFunc, boundTex, shade;
        float alphaRef;
    }

    private static boolean initialized;
    private static int prog;
    private static int uMvp, uTex, uUseTex, uAt, uAf, uAref;
    private static int frameFbo, frameTex, depthRb;
    private static int fbWidth, fbHeight;
    private static final float[] PRESENT_QUAD = {
            -1f, -1f, 0f, 1f, 1f, 1f, 1f, 0f, 0f,
             1f, -1f, 0f, 1f, 1f, 1f, 1f, 1f, 0f,
             1f,  1f, 0f, 1f, 1f, 1f, 1f, 1f, 1f,
            -1f,  1f, 0f, 1f, 1f, 1f, 1f, 0f, 1f
    };
    private static final float[] ID_MAT = identity();
    private static float clearR = 0f, clearG = 0f, clearB = 0f, clearA = 1f;
    private static boolean colorMaskVal = true;
    private static int vbo, ebo, quadEbo;
    private static int vboCap = 9 * 4096;
    private static int vboCursor = 0;
    private static int attribBase = 0;
    private static int quadCap = 0;
    private static int eboCap = 0;
    private static int eboCursor = 0;
    private static int boundEbo = 0;
    public static int profDraws = 0;
    public static long profDrawNs = 0;
    public static long profPresentNs = 0;

    // CPU vertex stream (XYZ, RGBA, UV = 9 floats per vertex)
    private static float[] vertices = new float[9 * 1024];
    private static ByteBuffer vertByteBuf;
    private static FloatBuffer vertFloatBuf;
    private static int vertUsed = 0;
    private static int primitive = -1;

    private static int[] dynIdx = new int[1024];
    private static ByteBuffer idxByteBuf;
    private static IntBuffer idxIntBuf;

    private static ByteBuffer texByteBuf;
    private static ByteBuffer readByteBuf;

    // Pipeline state
    private static final float[] mvp = identity();
    private static final float[][] bones = new float[32][16];
    private static final float[] color = {1f, 1f, 1f, 1f};
    private static final float[] uv = {0f, 0f};
    private static int shade = 7425;
    private static boolean tex2d, alphaTest, depthTest, cull, stencilTest, blendEnabled, scissor;
    private static boolean depthMask = true;
    private static int alphaFunc = 516, depthFunc = 515, cullMode = 1029, blendMode = 0;
    private static float alphaRef = 0f;
    private static final int[] scissorRect = {0, 0, 1, 1};
    private static int boundTex = 0;
    private static int texMin = 9729, texMag = 9729, texWrapS = 10497, texWrapT = 10497;
    private static int nextTex = 1;
    private static final HashMap<Integer, TexEntry> textures = new HashMap<>();
    private static final HashMap<Integer, Object> arrays = new HashMap<>();
    private static final ArrayDeque<AttribState> attribStack = new ArrayDeque<>();

    // RTT state
    private static TexEntry rttTex;
    private static int rttFbo, rttRb, rttW, rttH;
    private static int vpX = 0, vpY = 0, vpW = 1, vpH = 1;
    public static volatile int viewX = 0, viewY = 0, viewW = 1, viewH = 1;

    // Shadow of live GPU state
    private static boolean gDepthTest, gDepthMask = true, gStencilTest, gBlend, gScissor, gCull;
    private static int gDepthFunc = -1, gBlendMode = -1, gCullMode = -1, gUseTex = -1, gGlTex = -1;
    private static int gSx = -1, gSy = -1, gSw = -1, gSh = -1;
    private static int gAt = -1, gAf = -1;
    private static float gAref = Float.NaN;
    private static boolean gMvpDirty = true;

    private static final int[] tmpId = new int[1];

    private GLAndroid() {}

    private static float[] identity() {
        return new float[]{
                1, 0, 0, 0,
                0, 1, 0, 0,
                0, 0, 1, 0,
                0, 0, 0, 1
        };
    }

    private static int compileShader(int type, String src) {
        int s = GLES30.glCreateShader(type);
        GLES30.glShaderSource(s, src);
        GLES30.glCompileShader(s);
        int[] ok = new int[1];
        GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) {
            throw new RuntimeException("Shader compile failed: " + GLES30.glGetShaderInfoLog(s));
        }
        return s;
    }

    public static void initContext(int width, int height) {
        for (int i = 0; i < bones.length; i++) bones[i] = identity();
        textures.clear();
        arrays.clear();
        attribStack.clear();
        nextTex = 1;
        boundTex = 0;
        rttTex = null;
        rttFbo = 0;
        rttRb = 0;
        rttW = 0;
        rttH = 0;
        quadCap = 0;
        eboCap = 0;
        boundEbo = 0;
        vboCursor = 0;
        eboCursor = 0;
        attribBase = 0;
        fbWidth = 0;
        fbHeight = 0;
        gDepthTest = false; gDepthMask = true; gStencilTest = false; gBlend = false; gScissor = false; gCull = false;
        gDepthFunc = -1; gBlendMode = -1; gCullMode = -1; gUseTex = -1; gGlTex = -1;
        gSx = gSy = gSw = gSh = -1; gAt = -1; gAf = -1; gAref = Float.NaN; gMvpDirty = true;

        prog = GLES30.glCreateProgram();
        GLES30.glAttachShader(prog, compileShader(GLES30.GL_VERTEX_SHADER, VS));
        GLES30.glAttachShader(prog, compileShader(GLES30.GL_FRAGMENT_SHADER, FS));
        GLES30.glLinkProgram(prog);
        int[] ok = new int[1];
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) {
            throw new RuntimeException("Program link failed: " + GLES30.glGetProgramInfoLog(prog));
        }
        GLES30.glUseProgram(prog);
        uMvp = GLES30.glGetUniformLocation(prog, "uMVP");
        uTex = GLES30.glGetUniformLocation(prog, "uTex");
        uUseTex = GLES30.glGetUniformLocation(prog, "uUseTex");
        uAt = GLES30.glGetUniformLocation(prog, "uAlphaTest");
        uAf = GLES30.glGetUniformLocation(prog, "uAlphaFunc");
        uAref = GLES30.glGetUniformLocation(prog, "uAlphaRef");
        GLES30.glUniform1i(uTex, 0);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);

        int[] bufs = new int[3];
        GLES30.glGenBuffers(3, bufs, 0);
        vbo = bufs[0];
        ebo = bufs[1];
        quadEbo = bufs[2];
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0);
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glEnableVertexAttribArray(1);
        GLES30.glEnableVertexAttribArray(2);
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0);
        boundEbo = 0;

        int[] fb = new int[1];
        GLES30.glGenFramebuffers(1, fb, 0);
        frameFbo = fb[0];
        int[] tex = new int[1];
        GLES30.glGenTextures(1, tex, 0);
        frameTex = tex[0];
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, frameTex);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0);
        int[] rbs = new int[1];
        GLES30.glGenRenderbuffers(1, rbs, 0);
        depthRb = rbs[0];

        initialized = true;
        resize(width, height);
    }

    public static void resize(int width, int height) {
        if (!initialized) return;
        int w = Math.max(1, width);
        int h = Math.max(1, height);
        if (w == fbWidth && h == fbHeight) return;
        fbWidth = w;
        fbHeight = h;
        vpX = 0; vpY = 0; vpW = w; vpH = h;
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, frameFbo);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, frameTex);
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null);
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, frameTex, 0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0);
        gGlTex = -1;
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, depthRb);
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH24_STENCIL8, w, h);
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_STENCIL_ATTACHMENT, GLES30.GL_RENDERBUFFER, depthRb);
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, 0);
        int status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER);
        if (status != GLES30.GL_FRAMEBUFFER_COMPLETE) {
            Log.e(TAG, "Framebuffer incomplete: " + status);
        }
        GLES30.glViewport(0, 0, w, h);
    }

    public static void resetContext() {
        initialized = false;
        fbWidth = 0;
        fbHeight = 0;
        rttTex = null;
        textures.clear();
        arrays.clear();
        attribStack.clear();
    }

    public static void present() {
        present(fbWidth, fbHeight);
    }

    public static void present(int surfaceW, int surfaceH) {
        if (!initialized || rttTex != null) return;
        long pt0 = System.nanoTime();
        int sw = Math.max(1, surfaceW);
        int sh = Math.max(1, surfaceH);
        int fw = Math.max(1, fbWidth);
        int fh = Math.max(1, fbHeight);
        float scale = Math.min(sw / (float) fw, sh / (float) fh);
        int dw = Math.max(1, Math.round(fw * scale));
        int dh = Math.max(1, Math.round(fh * scale));
        int dx = (sw - dw) / 2;
        int dy = (sh - dh) / 2;
        viewX = dx;
        viewY = dy;
        viewW = dw;
        viewH = dh;
        // Present texture-backed frameFbo onto default framebuffer using fullscreen quad.
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
        GLES30.glColorMask(true, true, true, true);
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST);
        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        GLES30.glDisable(GLES30.GL_STENCIL_TEST);
        GLES30.glDisable(GLES30.GL_BLEND);
        GLES30.glDisable(GLES30.GL_CULL_FACE);
        GLES30.glViewport(0, 0, sw, sh);
        GLES30.glClearColor(0f, 0f, 0f, 1f);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT);
        GLES30.glViewport(dx, dy, dw, dh);
        GLES30.glUseProgram(prog);
        GLES30.glUniformMatrix4fv(uMvp, 1, false, ID_MAT, 0);
        GLES30.glUniform1i(uUseTex, 1);
        GLES30.glUniform1i(uAt, 0);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, frameTex);
        FloatBuffer qb = ensureVertBuf(36);
        qb.put(PRESENT_QUAD, 0, 36);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0);
        qb.position(0); GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 36, qb);
        qb.position(3); GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, 36, qb);
        qb.position(7); GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, 36, qb);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_FAN, 0, 4);

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, frameFbo);
        GLES30.glViewport(vpX, vpY, vpW, vpH);
        GLES30.glClearColor(clearR, clearG, clearB, clearA);
        GLES30.glColorMask(colorMaskVal, colorMaskVal, colorMaskVal, colorMaskVal);
        gDepthTest = false;
        gStencilTest = false;
        gBlend = false;
        gScissor = false;
        gCull = false;
        gUseTex = -1;
        gGlTex = -1;
        gAt = -1;
        gMvpDirty = true;
        vboCursor = 0;
        eboCursor = 0;
        profPresentNs += (System.nanoTime() - pt0);
    }

    private static void reserveVerts(int count) {
        if (vertices.length < count) {
            vertices = Arrays.copyOf(vertices, Math.max(count, vertices.length * 2));
        }
    }

    private static FloatBuffer ensureVertBuf(int floats) {
        int bytes = floats * 4;
        if (vertByteBuf == null || vertByteBuf.capacity() < bytes) {
            vertByteBuf = ByteBuffer.allocateDirect(Math.max(bytes, 9 * 4096 * 4)).order(ByteOrder.nativeOrder());
            vertFloatBuf = vertByteBuf.asFloatBuffer();
        }
        vertFloatBuf.clear();
        return vertFloatBuf;
    }

    private static IntBuffer ensureIdxBuf(int ints) {
        int bytes = ints * 4;
        if (idxByteBuf == null || idxByteBuf.capacity() < bytes) {
            idxByteBuf = ByteBuffer.allocateDirect(Math.max(bytes, 4096 * 4)).order(ByteOrder.nativeOrder());
            idxIntBuf = idxByteBuf.asIntBuffer();
        }
        idxIntBuf.clear();
        return idxIntBuf;
    }

    private static ByteBuffer ensureTexBuf(int bytes) {
        if (texByteBuf == null || texByteBuf.capacity() < bytes) {
            texByteBuf = ByteBuffer.allocateDirect(Math.max(bytes, 256 * 256 * 4)).order(ByteOrder.nativeOrder());
        }
        texByteBuf.clear();
        texByteBuf.limit(bytes);
        return texByteBuf;
    }

    private static void vertex(float x, float y, float z, float u, float v) {
        if (primitive < 0) return;
        reserveVerts(vertUsed + 9);
        vertices[vertUsed++] = x;
        vertices[vertUsed++] = y;
        vertices[vertUsed++] = z;
        vertices[vertUsed++] = color[0];
        vertices[vertUsed++] = color[1];
        vertices[vertUsed++] = color[2];
        vertices[vertUsed++] = color[3];
        vertices[vertUsed++] = u;
        vertices[vertUsed++] = v;
    }

    private static int glWrap(int param) {
        if (param == 10496 || param == 33071) return GLES30.GL_CLAMP_TO_EDGE;
        if (param == 33648) return GLES30.GL_MIRRORED_REPEAT;
        return GLES30.GL_REPEAT;
    }

    private static int maskToBits(int mask) {
        int m = 0;
        if ((mask & 16384) != 0) m |= GLES30.GL_COLOR_BUFFER_BIT;
        if ((mask & 256) != 0) m |= GLES30.GL_DEPTH_BUFFER_BIT;
        if ((mask & 1024) != 0) m |= GLES30.GL_STENCIL_BUFFER_BIT;
        return m;
    }

    private static void applyState() {
        if (gDepthTest != depthTest) {
            gDepthTest = depthTest;
            if (depthTest) GLES30.glEnable(GLES30.GL_DEPTH_TEST); else GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        }
        if (gDepthMask != depthMask) { gDepthMask = depthMask; GLES30.glDepthMask(depthMask); }
        if (gDepthFunc != depthFunc) { gDepthFunc = depthFunc; GLES30.glDepthFunc(depthFunc); }
        if (gStencilTest != stencilTest) {
            gStencilTest = stencilTest;
            if (stencilTest) GLES30.glEnable(GLES30.GL_STENCIL_TEST); else GLES30.glDisable(GLES30.GL_STENCIL_TEST);
        }
        boolean wantBlend = blendEnabled && blendMode != 0;
        if (gBlend != wantBlend) {
            gBlend = wantBlend;
            if (wantBlend) GLES30.glEnable(GLES30.GL_BLEND); else GLES30.glDisable(GLES30.GL_BLEND);
        }
        if (wantBlend && gBlendMode != blendMode) {
            gBlendMode = blendMode;
            switch (blendMode) {
                case 2: case 4: case 5: GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE); break;
                case 3: GLES30.glBlendFunc(GLES30.GL_DST_COLOR, GLES30.GL_ZERO); break;
                default: GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA); break;
            }
        }
        if (gScissor != scissor) {
            gScissor = scissor;
            if (scissor) GLES30.glEnable(GLES30.GL_SCISSOR_TEST); else GLES30.glDisable(GLES30.GL_SCISSOR_TEST);
        }
        if (scissor) {
            if (gSx != scissorRect[0] || gSy != scissorRect[1] || gSw != scissorRect[2] || gSh != scissorRect[3]) {
                gSx = scissorRect[0]; gSy = scissorRect[1]; gSw = scissorRect[2]; gSh = scissorRect[3];
                GLES30.glScissor(gSx, gSy, gSw, gSh);
            }
        }
        if (gCull != cull) {
            gCull = cull;
            if (cull) GLES30.glEnable(GLES30.GL_CULL_FACE); else GLES30.glDisable(GLES30.GL_CULL_FACE);
        }
        if (cull && gCullMode != cullMode) { gCullMode = cullMode; GLES30.glCullFace(cullMode); }
        if (gMvpDirty) { GLES30.glUniformMatrix4fv(uMvp, 1, false, mvp, 0); gMvpDirty = false; }
        TexEntry texObj = (tex2d && boundTex != 0) ? textures.get(boundTex) : null;
        int useTex = texObj != null ? 1 : 0;
        if (gUseTex != useTex) { gUseTex = useTex; GLES30.glUniform1i(uUseTex, useTex); }
        if (texObj != null && gGlTex != texObj.glTex) {
            gGlTex = texObj.glTex;
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texObj.glTex);
        }
        int at = alphaTest ? 1 : 0;
        if (gAt != at) { gAt = at; GLES30.glUniform1i(uAt, at); }
        if (at != 0) {
            if (gAf != alphaFunc) { gAf = alphaFunc; GLES30.glUniform1i(uAf, alphaFunc); }
            if (Float.compare(gAref, alphaRef) != 0) { gAref = alphaRef; GLES30.glUniform1f(uAref, alphaRef); }
        }
    }

    private static void ensureQuads(int q) {
        if (q <= quadCap) return;
        quadCap = Math.max(q, quadCap > 0 ? quadCap * 2 : 1024);
        int len = quadCap * 6;
        IntBuffer ib = ByteBuffer.allocateDirect(len * 4).order(ByteOrder.nativeOrder()).asIntBuffer();
        for (int i = 0; i < quadCap; i++) {
            int b0 = i * 4;
            ib.put(b0); ib.put(b0 + 1); ib.put(b0 + 2);
            ib.put(b0); ib.put(b0 + 2); ib.put(b0 + 3);
        }
        ib.flip();
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, quadEbo);
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, len * 4, ib, GLES30.GL_STATIC_DRAW);
        boundEbo = quadEbo;
    }

    private static void setAttribBase(int vertexOffset) {
        if (attribBase == vertexOffset) return;
        attribBase = vertexOffset;
        int baseBytes = vertexOffset * 36;
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 36, baseBytes);
        GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, 36, baseBytes + 12);
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, 36, baseBytes + 28);
    }

    private static int uploadDynIdx(int len) {
        if (boundEbo != ebo) {
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ebo);
            boundEbo = ebo;
        }
        IntBuffer ib = ensureIdxBuf(len);
        ib.put(dynIdx, 0, len);
        ib.flip();
        if (len > eboCap) {
            eboCap = Math.max(len, eboCap > 0 ? eboCap * 2 : 16384);
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, eboCap * 4, null, GLES30.GL_STREAM_DRAW);
            eboCursor = 0;
        } else if (eboCursor + len > eboCap) {
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, eboCap * 4, null, GLES30.GL_STREAM_DRAW);
            eboCursor = 0;
        }
        int offsetBytes = eboCursor * 4;
        GLES30.glBufferSubData(GLES30.GL_ELEMENT_ARRAY_BUFFER, offsetBytes, len * 4, ib);
        eboCursor += len;
        return offsetBytes;
    }

    private static void drawBatch(int mode, int n, float[] src) {
        if (!initialized || n <= 0) return;
        long dt0 = System.nanoTime();
        profDraws++;
        applyState();
        int floats = n * 9;
        FloatBuffer fb = ensureVertBuf(floats);
        fb.put(src, 0, floats);
        fb.position(0); GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 36, fb);
        fb.position(3); GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, 36, fb);
        fb.position(7); GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, 36, fb);

        int prim;
        switch (mode) {
            case 1: prim = GLES30.GL_LINES; break;
            case 2: prim = GLES30.GL_LINE_LOOP; break;
            case 3: prim = GLES30.GL_LINE_STRIP; break;
            case 4: prim = GLES30.GL_TRIANGLES; break;
            case 5: prim = GLES30.GL_TRIANGLE_STRIP; break;
            case 6: prim = GLES30.GL_TRIANGLE_FAN; break;
            case 7: {
                if (n == 4) { prim = GLES30.GL_TRIANGLE_FAN; break; }
                int q = n >> 2;
                if (q <= 0) return;
                ensureQuads(q);
                if (boundEbo != quadEbo) {
                    GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, quadEbo);
                    boundEbo = quadEbo;
                }
                GLES30.glDrawElements(GLES30.GL_TRIANGLES, q * 6, GLES30.GL_UNSIGNED_INT, 0);
                profDrawNs += (System.nanoTime() - dt0);
                return;
            }
            case 8: {
                int q = (n - 2) >> 1;
                if (q <= 0) return;
                int len = q * 6;
                if (dynIdx.length < len) dynIdx = new int[Math.max(len, dynIdx.length * 2)];
                for (int i = 0, j = 0; i < q; i++) {
                    int b0 = i * 2;
                    dynIdx[j++] = b0; dynIdx[j++] = b0 + 1; dynIdx[j++] = b0 + 3;
                    dynIdx[j++] = b0; dynIdx[j++] = b0 + 3; dynIdx[j++] = b0 + 2;
                }
                if (boundEbo != 0) {
                    GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0);
                    boundEbo = 0;
                }
                IntBuffer ib = ensureIdxBuf(len);
                ib.put(dynIdx, 0, len);
                ib.flip();
                GLES30.glDrawElements(GLES30.GL_TRIANGLES, len, GLES30.GL_UNSIGNED_INT, ib);
                profDrawNs += (System.nanoTime() - dt0);
                return;
            }
            case 9: {
                int len = Math.max(0, (n - 2) * 3);
                if (len == 0) return;
                if (dynIdx.length < len) dynIdx = new int[Math.max(len, dynIdx.length * 2)];
                for (int i = 0, j = 0; i < n - 2; i++) {
                    dynIdx[j++] = 0; dynIdx[j++] = i + 1; dynIdx[j++] = i + 2;
                }
                if (boundEbo != 0) {
                    GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0);
                    boundEbo = 0;
                }
                IntBuffer ib = ensureIdxBuf(len);
                ib.put(dynIdx, 0, len);
                ib.flip();
                GLES30.glDrawElements(GLES30.GL_TRIANGLES, len, GLES30.GL_UNSIGNED_INT, ib);
                profDrawNs += (System.nanoTime() - dt0);
                return;
            }
            default: prim = GLES30.GL_TRIANGLES; break;
        }
        GLES30.glDrawArrays(prim, 0, n);
        profDrawNs += (System.nanoTime() - dt0);
    }

    private static TexEntry getTex(int id, boolean create) {
        TexEntry t = textures.get(id);
        if (t == null && create) {
            GLES30.glGenTextures(1, tmpId, 0);
            t = new TexEntry(tmpId[0]);
            textures.put(id, t);
        }
        return t;
    }

    private static ByteBuffer toRGBA(Object pixels, int format, int type, int w, int h) {
        int n = w * h;
        ByteBuffer out = ensureTexBuf(n * 4);
        if (pixels == null) {
            for (int i = 0; i < n * 4; i++) out.put(i, (byte) 0);
            out.position(0);
            return out;
        }
        if (type == 5121 && pixels instanceof byte[]) {
            byte[] u8 = (byte[]) pixels;
            switch (format) {
                case 6408: out.put(u8, 0, Math.min(u8.length, n * 4)); break;
                case 6407:
                    for (int i = 0; i < n; i++) {
                        out.put(u8[i * 3]); out.put(u8[i * 3 + 1]); out.put(u8[i * 3 + 2]); out.put((byte) 255);
                    }
                    break;
                case 6409:
                    for (int i = 0; i < n; i++) {
                        byte v = u8[i]; out.put(v); out.put(v); out.put(v); out.put((byte) 255);
                    }
                    break;
                case 6406:
                    for (int i = 0; i < n; i++) {
                        out.put((byte) 255); out.put((byte) 255); out.put((byte) 255); out.put(u8[i]);
                    }
                    break;
                case 6410:
                    for (int i = 0; i < n; i++) {
                        byte v = u8[i * 2]; out.put(v); out.put(v); out.put(v); out.put(u8[i * 2 + 1]);
                    }
                    break;
                case 32993:
                    for (int i = 0; i < n; i++) {
                        out.put(u8[i * 4 + 2]); out.put(u8[i * 4 + 1]); out.put(u8[i * 4]); out.put(u8[i * 4 + 3]);
                    }
                    break;
                default: break;
            }
            out.position(0);
            return out;
        }
        if (pixels instanceof int[]) {
            int[] i32 = (int[]) pixels;
            for (int i = 0; i < n && i < i32.length; i++) {
                int v = i32[i];
                if (format == 32993 && type == 33639) {
                    out.put((byte) (v >> 16)); out.put((byte) (v >> 8)); out.put((byte) v); out.put((byte) (v >>> 24));
                } else if (format == 6408 && type == 32821) {
                    out.put((byte) (v >>> 24)); out.put((byte) (v >> 16)); out.put((byte) (v >> 8)); out.put((byte) v);
                } else if (format == 6408 && type == 33639) {
                    out.put((byte) v); out.put((byte) (v >> 8)); out.put((byte) (v >> 16)); out.put((byte) (v >>> 24));
                } else if (format == 32993 && type == 32821) {
                    out.put((byte) (v >> 8)); out.put((byte) (v >> 16)); out.put((byte) (v >>> 24)); out.put((byte) v);
                } else {
                    out.put((byte) (v >> 16)); out.put((byte) (v >> 8)); out.put((byte) v); out.put((byte) (v >>> 24));
                }
            }
            out.position(0);
            return out;
        }
        if (pixels instanceof short[]) {
            short[] s16 = (short[]) pixels;
            for (int i = 0; i < n && i < s16.length; i++) {
                int v = s16[i] & 0xFFFF;
                int r, g, b, a = 255;
                if (type == 33635) {
                    r = ((v >> 11) & 31) * 255 / 31; g = ((v >> 5) & 63) * 255 / 63; b = (v & 31) * 255 / 31;
                } else if (type == 33637) {
                    r = ((v >> 12) & 15) * 17; g = ((v >> 8) & 15) * 17; b = ((v >> 4) & 15) * 17; a = (v & 15) * 17;
                } else if (type == 33638) {
                    r = ((v >> 10) & 31) * 255 / 31; g = ((v >> 5) & 31) * 255 / 31; b = (v & 31) * 255 / 31; a = (v & 0x8000) != 0 ? 255 : 0;
                } else {
                    r = g = b = 0;
                }
                out.put((byte) r); out.put((byte) g); out.put((byte) b); out.put((byte) a);
            }
            out.position(0);
            return out;
        }
        out.position(0);
        return out;
    }

    // ---------------- All 55 GLGraphics delegation methods ----------------

    public static String n_kglGetString(int name) {
        if (name == 7938) return "1.1 KGL Android GLES3";
        if (name == 7939) return "";
        if (name == 7937) return "GA2-ZXD44 GLES3";
        if (name == 7936) return "GA2-ZXD44";
        return "";
    }

    public static void n_kglFlush() { if (initialized) GLES30.glFlush(); }

    public static void n_kglClear_I(int mask) {
        if (!initialized) return;
        if ((mask & 256) != 0 && gDepthMask != depthMask) { gDepthMask = depthMask; GLES30.glDepthMask(depthMask); }
        if (gScissor != scissor) {
            gScissor = scissor;
            if (scissor) GLES30.glEnable(GLES30.GL_SCISSOR_TEST); else GLES30.glDisable(GLES30.GL_SCISSOR_TEST);
        }
        if (scissor && (gSx != scissorRect[0] || gSy != scissorRect[1] || gSw != scissorRect[2] || gSh != scissorRect[3])) {
            gSx = scissorRect[0]; gSy = scissorRect[1]; gSw = scissorRect[2]; gSh = scissorRect[3];
            GLES30.glScissor(gSx, gSy, gSw, gSh);
        }
        GLES30.glClear(maskToBits(mask));
    }

    public static void n_kglClear_IIIII(int mask, int x, int y, int w, int h) {
        if (!initialized) return;
        if ((mask & 256) != 0 && gDepthMask != depthMask) { gDepthMask = depthMask; GLES30.glDepthMask(depthMask); }
        if (!gScissor) { gScissor = true; GLES30.glEnable(GLES30.GL_SCISSOR_TEST); }
        GLES30.glScissor(x, y, w, h); gSx = x; gSy = y; gSw = w; gSh = h;
        GLES30.glClear(maskToBits(mask));
        gScissor = false; GLES30.glDisable(GLES30.GL_SCISSOR_TEST);
    }

    public static void n_kglClearColor(float r, float g, float b, float a) {
        clearR = r; clearG = g; clearB = b; clearA = a;
        if (initialized) GLES30.glClearColor(r, g, b, a);
    }
    public static void n_kglReadBuffer(int mode) {}

    public static void n_kglReadPixels(int x, int y, int w, int h, int format, int type, Object pixels) {
        if (!initialized || pixels == null || w <= 0 || h <= 0) return;
        int n = w * h;
        int bytes = n * 4;
        if (readByteBuf == null || readByteBuf.capacity() < bytes) {
            readByteBuf = ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder());
        }
        readByteBuf.clear();
        readByteBuf.limit(bytes);
        GLES30.glReadPixels(x, y, w, h, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, readByteBuf);
        if (pixels instanceof int[]) {
            int[] out = (int[]) pixels;
            for (int i = 0; i < n && i < out.length; i++) {
                int r = readByteBuf.get(i * 4) & 0xFF;
                int g = readByteBuf.get(i * 4 + 1) & 0xFF;
                int b = readByteBuf.get(i * 4 + 2) & 0xFF;
                int a = readByteBuf.get(i * 4 + 3) & 0xFF;
                if (format == 32993 && type == 33639) out[i] = (a << 24) | (r << 16) | (g << 8) | b;
                else out[i] = (r << 24) | (g << 16) | (b << 8) | a;
            }
        } else if (pixels instanceof byte[]) {
            byte[] out = (byte[]) pixels;
            if (format == 6409) {
                for (int i = 0; i < n && i < out.length; i++) {
                    int r = readByteBuf.get(i * 4) & 0xFF;
                    int g = readByteBuf.get(i * 4 + 1) & 0xFF;
                    int b = readByteBuf.get(i * 4 + 2) & 0xFF;
                    out[i] = (byte) Math.round(r * 0.299f + g * 0.587f + b * 0.114f);
                }
            } else {
                readByteBuf.position(0);
                readByteBuf.get(out, 0, Math.min(bytes, out.length));
            }
        }
    }

    public static void n_kglAlphaFunc(int func, float ref) { alphaFunc = func; alphaRef = ref; }
    public static void n_kglColorMask(boolean b) {
        colorMaskVal = b;
        if (initialized) GLES30.glColorMask(b, b, b, b);
    }
    public static void n_kglDepthFunc(int f) { depthFunc = f; }
    public static void n_kglDepthMask(boolean b) { depthMask = b; }
    public static void n_kglDepthWrite(int b) { depthMask = b != 0; }
    public static void n_kglCullFace(int f) { cullMode = f; }

    public static void n_kglSetEnable(int cap, boolean on) {
        if (cap == 3042) blendEnabled = on;
        else if (cap == 2884) cull = on;
        else if (cap == 2929) depthTest = on;
        else if (cap == 3008) alphaTest = on;
        else if (cap == 3553) tex2d = on;
        else if (cap == 3089) scissor = on;
        else if (cap == 2960) stencilTest = on;
        else if (cap == 32823 && initialized) {
            if (on) GLES30.glEnable(GLES30.GL_POLYGON_OFFSET_FILL);
            else GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL);
        }
    }

    public static void n_kglStencilFunc(int func, int ref, int mask) { if (initialized) GLES30.glStencilFunc(func, ref, mask); }
    public static void n_kglStencilOp(int fail, int zfail, int zpass) { if (initialized) GLES30.glStencilOp(fail, zfail, zpass); }
    public static void n_kglFillMode(int v) {}
    public static void n_kglLineWidth(float w) { if (initialized) GLES30.glLineWidth(Math.max(1f, w)); }
    public static void n_kglPointSize(float s) {}
    public static void n_kglShadeModel(int v) { shade = v; }
    public static void n_kglPolygonOffset(float v) { if (initialized) GLES30.glPolygonOffset(v, v); }
    public static void n_kglSetBlend(int mode) { blendMode = mode; }

    public static void n_kglScissor(int x, int y, int w, int h) {
        scissor = w > 0 && h > 0;
        scissorRect[0] = x; scissorRect[1] = y; scissorRect[2] = w; scissorRect[3] = h;
    }

    public static void n_kglBegin(int mode) { primitive = mode; vertUsed = 0; }
    public static void n_kglEnd() {
        if (primitive >= 0) drawBatch(primitive, vertUsed / 9, vertices);
        primitive = -1;
    }

    public static void n_kglColor3f(float r, float g, float b) { color[0] = r; color[1] = g; color[2] = b; color[3] = 1f; }
    public static void n_kglColor4f(float r, float g, float b, float a) { color[0] = r; color[1] = g; color[2] = b; color[3] = a; }
    public static void n_kglColor1ui(int rgba) {
        color[0] = ((rgba >>> 24) & 0xFF) / 255f;
        color[1] = ((rgba >>> 16) & 0xFF) / 255f;
        color[2] = ((rgba >>> 8) & 0xFF) / 255f;
        color[3] = (rgba & 0xFF) / 255f;
    }
    public static void n_kglColor4ub(byte r, byte g, byte b, byte a) {
        color[0] = (r & 0xFF) / 255f;
        color[1] = (g & 0xFF) / 255f;
        color[2] = (b & 0xFF) / 255f;
        color[3] = (a & 0xFF) / 255f;
    }
    public static void n_kglVertex2f(float x, float y) { vertex(x, y, 0f, uv[0], uv[1]); }
    public static void n_kglVertex3f(float x, float y, float z) { vertex(x, y, z, uv[0], uv[1]); }
    public static void n_kglTexCoord2f(float u, float v) { uv[0] = u; uv[1] = v; }
    public static void n_kglT2fV2f(float u, float v, float x, float y) { vertex(x, y, 0f, u, v); }

    public static void n_kglTextureStage(int s) {}
    public static int n_kglGetTextureStageState(int pname) {
        if (pname == 4096 || pname == 4097) {
            TexEntry t = textures.get(boundTex);
            return t == null ? 0 : (pname == 4096 ? t.w : t.h);
        }
        if (pname == 10241) return texMin;
        if (pname == 10240) return texMag;
        if (pname == 10242) return texWrapS;
        if (pname == 10243) return texWrapT;
        return 0;
    }
    public static void n_kglTextureStageState(int pname, int param) {
        if (pname == 10240) texMag = param;
        else if (pname == 10241) texMin = param;
        else if (pname == 10242) texWrapS = param;
        else if (pname == 10243) texWrapT = param;
        TexEntry t = textures.get(boundTex);
        if (initialized && t != null) {
            if (gGlTex != t.glTex) { GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t.glTex); gGlTex = t.glTex; }
            if (pname == 10240) { t.mag = param == 9728 ? GLES30.GL_NEAREST : GLES30.GL_LINEAR; GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, t.mag); }
            else if (pname == 10241) { t.min = param == 9728 ? GLES30.GL_NEAREST : GLES30.GL_LINEAR; GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, t.min); }
            else if (pname == 10242) { t.wrapS = glWrap(param); GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, t.wrapS); }
            else if (pname == 10243) { t.wrapT = glWrap(param); GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, t.wrapT); }
        }
    }

    public static void n_kglBindTexture(int id) { boundTex = id; tex2d = id != 0; }
    public static int n_kglCreateTexture() {
        int id = nextTex++;
        if (!initialized) return id;
        TexEntry t = getTex(id, true);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t.glTex);
        gGlTex = t.glTex;
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        return id;
    }
    public static void n_kglDeleteTexture(int id) {
        TexEntry t = textures.remove(id);
        if (initialized && t != null) {
            if (gGlTex == t.glTex) gGlTex = -1;
            tmpId[0] = t.glTex;
            GLES30.glDeleteTextures(1, tmpId, 0);
        }
        if (boundTex == id) boundTex = 0;
    }

    public static void n_kglTexImage2D(int texid, int target, int level, int internalformat, int w, int h, int flags, int format, int type, Object pixels) {
        if (!initialized || w <= 0 || h <= 0) return;
        TexEntry t = getTex(texid, true);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t.glTex);
        ByteBuffer rgba = toRGBA(pixels, format, type, w, h);
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 4);
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, rgba);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, glWrap(texWrapS));
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, glWrap(texWrapT));
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        t.w = w; t.h = h; t.loaded = true;
        // AbstractTexture queries level zero and may upload subimages immediately.
        boundTex = texid;
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0);
        gGlTex = -1;
    }

    public static void n_kglTexSubImage2D(int target, int level, int xoff, int yoff, int w, int h, int format, int type, Object pixels) {
        if (!initialized || w <= 0 || h <= 0) return;
        TexEntry t = textures.get(boundTex);
        if (t == null) return;
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t.glTex);
        ByteBuffer rgba = toRGBA(pixels, format, type, w, h);
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 4);
        GLES30.glTexSubImage2D(GLES30.GL_TEXTURE_2D, 0, xoff, yoff, w, h, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, rgba);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0);
        gGlTex = -1;
    }

    public static void n_kglUnpackMode(int x, int y, int r, int a) {}

    public static void n_kglStartRenderTexture(int texid, int x, int y, int w, int h, int fmt) {
        if (!initialized) return;
        int rw = Math.max(1, w);
        int rh = Math.max(1, h);
        TexEntry t = getTex(texid, true);
        if (!t.loaded || t.w != rw || t.h != rh) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t.glTex);
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, rw, rh, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
            t.w = rw; t.h = rh; t.loaded = true;
        }
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0);
        gGlTex = -1;
        if (rttFbo == 0) { GLES30.glGenFramebuffers(1, tmpId, 0); rttFbo = tmpId[0]; }
        if (rttRb == 0) { GLES30.glGenRenderbuffers(1, tmpId, 0); rttRb = tmpId[0]; }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, rttFbo);
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, t.glTex, 0);
        if (rttW != rw || rttH != rh) {
            GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, rttRb);
            GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH24_STENCIL8, rw, rh);
            GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_STENCIL_ATTACHMENT, GLES30.GL_RENDERBUFFER, rttRb);
            rttW = rw; rttH = rh;
        }
        rttTex = t;
        GLES30.glViewport(0, 0, rw, rh);
    }

    public static void n_kglFinishRenderTexture() {
        if (!initialized || rttTex == null) return;
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, frameFbo);
        gGlTex = -1;
        rttTex.loaded = true;
        rttTex = null;
        GLES30.glViewport(vpX, vpY, vpW, vpH);
    }

    public static void n_kglRenderMode(int m) {}
    public static void n_kglLightingColor(float r, float g, float b, float a) {}
    public static void n_kglTexGen(int mode, float[] mat) {}
    public static void n_kglSetupShadow(int a0, float[] a1, int a2) {}
    public static void n_kglFinishShadow(int a0) {}

    public static void n_kglSetMatrix(int which, float[] m) {
        if (m == null || m.length < 16) return;
        if (which == 0) {
            System.arraycopy(m, 0, mvp, 0, 16);
            gMvpDirty = true;
        } else if (which >= 20 && which < 52) {
            System.arraycopy(m, 0, bones[which - 20], 0, 16);
        }
    }

    public static void n_kglViewPort(int x, int y, int w, int h) {
        vpX = x; vpY = y; vpW = Math.max(0, w); vpH = Math.max(0, h);
        if (initialized) GLES30.glViewport(vpX, vpY, vpW, vpH);
    }

    public static void n_kglPushAttrib(int bits) {
        AttribState s = new AttribState();
        s.color = color.clone();
        s.uv = uv.clone();
        s.blendEnabled = blendEnabled;
        s.blendMode = blendMode;
        s.depthMask = depthMask;
        s.depthTest = depthTest;
        s.stencilTest = stencilTest;
        s.alphaTest = alphaTest;
        s.alphaFunc = alphaFunc;
        s.alphaRef = alphaRef;
        s.tex2d = tex2d;
        s.cull = cull;
        s.boundTex = boundTex;
        s.shade = shade;
        attribStack.push(s);
    }

    public static void n_kglPopAttrib() {
        AttribState s = attribStack.poll();
        if (s == null) return;
        System.arraycopy(s.color, 0, color, 0, 4);
        System.arraycopy(s.uv, 0, uv, 0, 2);
        blendEnabled = s.blendEnabled;
        blendMode = s.blendMode;
        depthMask = s.depthMask;
        depthTest = s.depthTest;
        stencilTest = s.stencilTest;
        alphaTest = s.alphaTest;
        alphaFunc = s.alphaFunc;
        alphaRef = s.alphaRef;
        tex2d = s.tex2d;
        cull = s.cull;
        boundTex = s.boundTex;
        shade = s.shade;
    }

    public static void n_kglPointer(int type, Object data) {
        if (data == null) arrays.remove(type);
        else arrays.put(type, data);
    }

    public static void n_kglDrawIndexed(int mode, int start, int end, int count, int type, Object indices) {
        Object posO = arrays.get(32884);
        if (!(posO instanceof float[]) || count <= 0) return;
        float[] posA = (float[]) posO;
        float[] uvA = arrays.get(32888) instanceof float[] ? (float[]) arrays.get(32888) : null;
        byte[] colA = arrays.get(32886) instanceof byte[] ? (byte[]) arrays.get(32886) : null;
        float[] weights = arrays.get(32889) instanceof float[] ? (float[]) arrays.get(32889) : null;
        short[] sIdx = indices instanceof short[] ? (short[]) indices : null;
        int[] iIdx = indices instanceof int[] ? (int[]) indices : null;
        byte[] bIdx = indices instanceof byte[] ? (byte[]) indices : null;

        int startI = Math.max(0, start);
        reserveVerts(count * 9);
        float cr = color[0], cg = color[1], cb = color[2], ca = color[3];
        float u0 = uv[0], v0 = uv[1];
        float inv255 = 1f / 255f;
        int p = 0;

        for (int k = 0; k < count; k++) {
            int ii = startI + k;
            int vi;
            if (sIdx != null) vi = sIdx[ii] & 0xFFFF;
            else if (iIdx != null) vi = iIdx[ii];
            else if (bIdx != null) vi = bIdx[ii] & 0xFF;
            else vi = ii;

            int p3 = vi * 3;
            float x = posA[p3], y = posA[p3 + 1], z = posA[p3 + 2];
            if (weights != null) {
                float sx = 0, sy = 0, sz = 0, sum = 0;
                for (int j = vi * 4; j < vi * 4 + 4; j++) {
                    float value = weights[j];
                    int index = (int) value;
                    float w = value - index;
                    if (w > 0f && index >= 0 && index < bones.length) {
                        float[] m = bones[index];
                        sx += w * (m[0] * x + m[4] * y + m[8] * z + m[12]);
                        sy += w * (m[1] * x + m[5] * y + m[9] * z + m[13]);
                        sz += w * (m[2] * x + m[6] * y + m[10] * z + m[14]);
                        sum += w;
                    }
                }
                if (sum > 0f) { x = sx / sum; y = sy / sum; z = sz / sum; }
            }
            vertices[p++] = x;
            vertices[p++] = y;
            vertices[p++] = z;
            if (colA != null) {
                int c4 = vi * 4;
                vertices[p++] = (colA[c4] & 0xFF) * inv255;
                vertices[p++] = (colA[c4 + 1] & 0xFF) * inv255;
                vertices[p++] = (colA[c4 + 2] & 0xFF) * inv255;
                vertices[p++] = (colA[c4 + 3] & 0xFF) * inv255;
            } else {
                vertices[p++] = cr; vertices[p++] = cg; vertices[p++] = cb; vertices[p++] = ca;
            }
            if (uvA != null) {
                int u2 = vi * 2;
                vertices[p++] = uvA[u2];
                vertices[p++] = uvA[u2 + 1];
            } else {
                vertices[p++] = u0;
                vertices[p++] = v0;
            }
        }
        drawBatch(mode, count, vertices);
    }
}
