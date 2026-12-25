// OpenGL 1.x fixed-pipeline subset (Kotori KGL) -> WebGL2 for GA2-ZXD44.
// All GLWeb natives from patch/src/kotori/gfx/GLWeb.java are implemented in N.
export function createGL(canvas) {
  const gl = canvas.getContext('webgl2', {
    alpha: false, antialias: false, depth: false, stencil: false,
    powerPreference: 'high-performance',
  });
  if (!gl) throw new Error('WebGL2 not available');

  // Java can yield mid-frame. Publish only on swapBuffers.
  const frame = gl.createFramebuffer();
  const colorBuffer = gl.createRenderbuffer(), depthBuffer = gl.createRenderbuffer();
  let width = 0, height = 0;
  function resize() {
    if (width === canvas.width && height === canvas.height) return;
    width = canvas.width;
    height = canvas.height;
    gl.bindFramebuffer(gl.FRAMEBUFFER, frame);
    for (const [rb, format, attachment] of [
      [colorBuffer, gl.RGBA8, gl.COLOR_ATTACHMENT0],
      [depthBuffer, gl.DEPTH24_STENCIL8, gl.DEPTH_STENCIL_ATTACHMENT],
    ]) {
      gl.bindRenderbuffer(gl.RENDERBUFFER, rb);
      gl.renderbufferStorage(gl.RENDERBUFFER, format, width, height);
      gl.framebufferRenderbuffer(gl.FRAMEBUFFER, attachment, gl.RENDERBUFFER, rb);
    }
    gl.bindRenderbuffer(gl.RENDERBUFFER, null);
    if (gl.checkFramebufferStatus(gl.FRAMEBUFFER) !== gl.FRAMEBUFFER_COMPLETE)
      throw Error('Cannot allocate game framebuffer');
  }
  function present() {
    if (st.rtt) return;
    if (gpu.scissor) gl.disable(gl.SCISSOR_TEST);
    gl.bindFramebuffer(gl.DRAW_FRAMEBUFFER, null);
    gl.blitFramebuffer(0,0,width,height,0,0,width,height,gl.COLOR_BUFFER_BIT,gl.NEAREST);
    gl.bindFramebuffer(gl.DRAW_FRAMEBUFFER, frame);
    if (gpu.scissor) gl.enable(gl.SCISSOR_TEST);
  }

  // ---------------- shaders ----------------
  const vs = `#version 300 es
layout(location=0) in vec3 aPos;
layout(location=1) in vec4 aCol;
layout(location=2) in vec2 aUV;
uniform mat4 uMVP;
out vec4 vCol;
out vec2 vUV;
void main(){ gl_Position = uMVP * vec4(aPos, 1.0); vCol = aCol; vUV = aUV; }`;
  const fs = `#version 300 es
precision mediump float;
in vec4 vCol; in vec2 vUV;
uniform sampler2D uTex;
uniform int uUseTex; uniform int uAlphaTest; uniform int uAlphaFunc; uniform float uAlphaRef;
out vec4 o;
void main(){
  vec4 c = vCol;
  if (uUseTex == 1) c *= texture(uTex, vUV);
  if (uAlphaTest == 1) {
    float a = c.a; bool pass = true;
    if (uAlphaFunc == 516) pass = a > uAlphaRef;
    else if (uAlphaFunc == 518) pass = a >= uAlphaRef;
    else if (uAlphaFunc == 517) pass = a < uAlphaRef;
    else if (uAlphaFunc == 514) pass = a <= uAlphaRef;
    else if (uAlphaFunc == 513) pass = false;
    else if (uAlphaFunc == 515) pass = a == uAlphaRef;
    else if (uAlphaFunc == 519) pass = a != uAlphaRef;
    if (!pass) discard;
  }
  o = c;
}`;
  function sh(type, src) {
    const s = gl.createShader(type); gl.shaderSource(s, src); gl.compileShader(s);
    if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s));
    return s;
  }
  const prog = gl.createProgram();
  gl.attachShader(prog, sh(gl.VERTEX_SHADER, vs));
  gl.attachShader(prog, sh(gl.FRAGMENT_SHADER, fs));
  gl.linkProgram(prog);
  if (!gl.getProgramParameter(prog, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(prog));
  gl.useProgram(prog);
  const U = {
    mvp: gl.getUniformLocation(prog, 'uMVP'), tex: gl.getUniformLocation(prog, 'uTex'),
    useTex: gl.getUniformLocation(prog, 'uUseTex'), at: gl.getUniformLocation(prog, 'uAlphaTest'),
    af: gl.getUniformLocation(prog, 'uAlphaFunc'), aref: gl.getUniformLocation(prog, 'uAlphaRef'),
  };
  gl.uniform1i(U.tex, 0);

  // ---------------- state ----------------
  const I = () => new Float32Array([1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]);
  const st = {
    mvp: I(), mv: I(),
    color: [1, 1, 1, 1], uv: [0, 0],
    shade: 7425,
    tex2d: false, alphaTest: false, alphaFunc: 516, alphaRef: 0,
    depthTest: false, depthFunc: 515, depthMask: true,
    cull: false, cullMode: 1029,
    stencilTest: false,
    blendEnabled: false, blendMode: 0,
    scissor: false, scissorRect: [0, 0, 1, 1],
    polyOffset: 0, fillMode: 0,
    boundTex: 0, stage: 0,
    textures: new Map(), nextTex: 1,
    arrays: {},        // 32884 pos, 32885 normal, 32886 color, 32888 uv, 32889 weight
    rtt: null, rttFbo: null, rttRb: null, rttW: 0, rttH: 0, rttWarned: false,
    attribStack: [],
    texStageState: { min: 9729, mag: 9729, wrapS: 10497, wrapT: 10497 },
    stats: { batches: 0, texUploads: 0, draws: 0 },
  };

  // Shadow of live WebGL2 pipeline state so applyState() skips redundant API calls.
  const gpu = {
    depthTest: false, depthMask: true, depthFunc: -1,
    stencilTest: false,
    blend: false, blendMode: -1,
    scissor: false, sx: -1, sy: -1, sw: -1, sh: -1,
    cull: false, cullMode: -1,
    useTex: -1, glTex: null,
    at: -1, af: -1, aref: NaN,
    mvpDirty: true,
  };
  gl.activeTexture(gl.TEXTURE0);

  // ---------------- immediate mode ----------------
  // One reusable stream of XYZ, RGBA, UV per vertex for UI and mesh draws.
  let vertices = new Float32Array(9*1024), used = 0, primitive = -1;
  function reserve(count) {
    if (vertices.length >= count) return;
    const larger = new Float32Array(Math.max(count,vertices.length*2));
    larger.set(vertices);
    vertices = larger;
  }
  function vertex(x,y,z,u,v) {
    if (primitive < 0) return;
    reserve(used+9);
    const c = st.color;
    vertices[used++] = x; vertices[used++] = y; vertices[used++] = z;
    vertices[used++] = c[0]; vertices[used++] = c[1]; vertices[used++] = c[2]; vertices[used++] = c[3];
    vertices[used++] = u; vertices[used++] = v;
  }
  function colorF(r, g, b, a) { st.color[0] = r; st.color[1] = g; st.color[2] = b; st.color[3] = a; }

  const N = {};

  // ---- immediate mode ----
  N.n_kglBegin = mode => { primitive = mode; used = 0; };
  N.n_kglEnd = () => {
    if (primitive >= 0) drawBatch(primitive,used/9,vertices);
    primitive = -1;
  };
  N.n_kglDrawVerts = (mode, vbuf, floatCount) => {
    if (floatCount > 0) drawBatch(mode, (floatCount / 9) | 0, vbuf);
  };
  N.n_kglVertex2f = (x,y) => vertex(x,y,0,st.uv[0],st.uv[1]);
  N.n_kglVertex3f = (x,y,z) => vertex(x,y,z,st.uv[0],st.uv[1]);
  N.n_kglTexCoord2f = (u,v) => { st.uv[0] = u; st.uv[1] = v; };
  N.n_kglT2fV2f = (u,v,x,y) => vertex(x,y,0,u,v);
  N.n_kglColor3f = (r, g, b) => colorF(r, g, b, 1);
  N.n_kglColor4f = (r, g, b, a) => colorF(r, g, b, a);
  N.n_kglColor1ui = (rgba) => {
    const u = rgba >>> 0;
    colorF((u >>> 24) / 255, ((u >> 16) & 255) / 255, ((u >> 8) & 255) / 255, (u & 255) / 255);
  };
  N.n_kglColor4ub = (r, g, b, a) => colorF((r & 255) / 255, (g & 255) / 255, (b & 255) / 255, (a & 255) / 255);

  // ---- state setters ----
  N.n_kglSetEnable = (cap, on) => {
    const b = !!on;
    if (cap === 3042) st.blendEnabled = b;
    else if (cap === 2884) st.cull = b;
    else if (cap === 2929) st.depthTest = b;
    else if (cap === 3008) st.alphaTest = b;
    else if (cap === 3553) st.tex2d = b;
    else if (cap === 3089) st.scissor = b;
    else if (cap === 2960) st.stencilTest = b;
    else if (cap === 32823) { if (b) gl.enable(gl.POLYGON_OFFSET_FILL); else gl.disable(gl.POLYGON_OFFSET_FILL); }
  };
  N.n_kglSetBlend = (mode) => { st.blendMode = mode; };
  N.n_kglFillMode = (v) => { st.fillMode = v; };
  N.n_kglShadeModel = (v) => { st.shade = v; };
  N.n_kglDepthFunc = (f) => { st.depthFunc = f; };
  N.n_kglDepthMask = (b) => { st.depthMask = !!b; };
  N.n_kglDepthWrite = (b) => { st.depthMask = !!b; };
  N.n_kglColorMask = (b) => gl.colorMask(!!b, !!b, !!b, !!b);
  N.n_kglCullFace = (f) => { st.cullMode = f; };
  N.n_kglAlphaFunc = (func, ref) => { st.alphaFunc = func; st.alphaRef = ref; };
  N.n_kglLineWidth = (w) => gl.lineWidth(Math.max(1, w));
  N.n_kglPointSize = (s) => {};
  N.n_kglPolygonOffset = (v) => { gl.polygonOffset(v, v); };
  N.n_kglScissor = (x, y, w, h) => {
    st.scissor = w > 0 && h > 0;
    st.scissorRect[0] = x; st.scissorRect[1] = y; st.scissorRect[2] = w; st.scissorRect[3] = h;
  };
  N.n_kglStencilFunc = (func, ref, mask) => { gl.stencilFunc(func, ref, mask >>> 0); };
  N.n_kglStencilOp = (fail, zfail, zpass) => { gl.stencilOp(fail, zfail, zpass); };
  N.n_kglViewPort = (x, y, w, h) => { cx = x; cy = y; cw = w; ch = h; gl.viewport(x, y, Math.max(0, w), Math.max(0, h)); };
  let cx = 0, cy = 0, cw = 1, ch = 1;
  N.n_kglClearColor = (r, g, b, a) => gl.clearColor(r, g, b, a);
  N.n_kglClear_I = (mask) => {
    if ((mask & 256) && gpu.depthMask !== st.depthMask) { gpu.depthMask = st.depthMask; gl.depthMask(st.depthMask); }
    if (gpu.scissor !== st.scissor) {
      gpu.scissor = st.scissor;
      if (st.scissor) gl.enable(gl.SCISSOR_TEST); else gl.disable(gl.SCISSOR_TEST);
    }
    if (st.scissor) {
      const r = st.scissorRect;
      if (gpu.sx !== r[0] || gpu.sy !== r[1] || gpu.sw !== r[2] || gpu.sh !== r[3]) {
        gpu.sx = r[0]; gpu.sy = r[1]; gpu.sw = r[2]; gpu.sh = r[3];
        gl.scissor(r[0], r[1], r[2], r[3]);
      }
    }
    gl.clear(maskToBits(mask));
  };
  N.n_kglClear_IIIII = (mask, x, y, w, h) => {
    if ((mask & 256) && gpu.depthMask !== st.depthMask) { gpu.depthMask = st.depthMask; gl.depthMask(st.depthMask); }
    if (!gpu.scissor) { gpu.scissor = true; gl.enable(gl.SCISSOR_TEST); }
    gl.scissor(x, y, w, h); gpu.sx = x; gpu.sy = y; gpu.sw = w; gpu.sh = h;
    gl.clear(maskToBits(mask));
    gpu.scissor = false; gl.disable(gl.SCISSOR_TEST);
  };
  N.n_kglFlush = () => gl.flush();
  N.n_kglReadBuffer = () => {};
  N.n_kglGetString = (name) => {
    if (name === 7938) return '1.1 KGL Web';
    if (name === 7939) return ''; // no extensions -> engine uses simple paths
    if (name === 7937) return 'GA2-ZXD44 WebGL2';
    if (name === 7936) return 'GA2-ZXD44';
    return '';
  };
  function glWrap(param) {
    if (param === 10496 || param === 33071) return gl.CLAMP_TO_EDGE;
    if (param === 33648) return gl.MIRRORED_REPEAT;
    return gl.REPEAT;
  }
  N.n_kglGetTextureStageState = (pname) => {
    if (pname === 10241) return st.texStageState.min;
    if (pname === 10240) return st.texStageState.mag;
    if (pname === 10242) return st.texStageState.wrapS;
    if (pname === 10243) return st.texStageState.wrapT;
    return 0;
  };
  N.n_kglTextureStage = (s) => { st.stage = s; };
  N.n_kglTextureStageState = (pname, param) => {
    if (pname === 10240) st.texStageState.mag = param;
    else if (pname === 10241) st.texStageState.min = param;
    else if (pname === 10242) st.texStageState.wrapS = param;
    else if (pname === 10243) st.texStageState.wrapT = param;
    const t = st.textures.get(st.boundTex);
    if (t && t.tex) {
      if (gpu.glTex !== t.tex) { gl.bindTexture(gl.TEXTURE_2D, t.tex); gpu.glTex = t.tex; }
      if (pname === 10240) { t.mag = param === 9728 ? gl.NEAREST : gl.LINEAR; gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, t.mag); }
      else if (pname === 10241) { t.min = param === 9728 ? gl.NEAREST : gl.LINEAR; gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, t.min); }
      else if (pname === 10242) { t.wrapS = glWrap(param); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, t.wrapS); }
      else if (pname === 10243) { t.wrapT = glWrap(param); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, t.wrapT); }
    }
  };
  N.n_kglUnpackMode = (x, y, r, a) => { st.unpack = [x, y, r, a]; };
  N.n_kglRenderMode = (m) => { st.renderMode = m; };
  N.n_kglLightingColor = (r, g, b, a) => { st.lightColor = [r, g, b, a]; };
  N.n_kglTexGen = (mode, mat) => { st.texGen = [mode, mat]; };
  N.n_kglPushAttrib = (bits) => {
    st.attribStack.push({
      color: st.color.slice(), uv: st.uv.slice(), blendEnabled: st.blendEnabled, blendMode: st.blendMode,
      depthMask: st.depthMask, depthTest: st.depthTest, stencilTest: st.stencilTest,
      alphaTest: st.alphaTest, alphaFunc: st.alphaFunc,
      alphaRef: st.alphaRef, tex2d: st.tex2d, cull: st.cull, boundTex: st.boundTex, shade: st.shade,
    });
  };
  N.n_kglPopAttrib = () => {
    const a = st.attribStack.pop();
    if (!a) return;
    Object.assign(st, a);
  };

  // ---- matrices ----
  const bones = Array.from({length:32}, I);
  N.n_kglSetMatrix = (which, m) => {
    if (which === 0) { st.mvp.set(m); gpu.mvpDirty = true; }
    else if (which >= 20 && which < 52) bones[which - 20].set(m);
  };

  // ---- buffers ----
  const vbo = gl.createBuffer(), ebo = gl.createBuffer(), quadEbo = gl.createBuffer();
  let vboCap = 9 * 16384, cursor = 0;
  gl.bindBuffer(gl.ARRAY_BUFFER, vbo);
  gl.bufferData(gl.ARRAY_BUFFER, vboCap * 4, gl.STREAM_DRAW);
  for (const [index,size,offset] of [[0,3,0],[1,4,12],[2,2,28]]) {
    gl.enableVertexAttribArray(index);
    gl.vertexAttribPointer(index,size,gl.FLOAT,false,36,offset);
  }
  let quadCap = 0, boundEbo = null;
  function ensureQuads(q) {
    if (q <= quadCap) return;
    quadCap = Math.max(q, quadCap ? quadCap * 2 : 1024);
    const idx = new Uint32Array(quadCap * 6);
    for (let i = 0, j = 0; i < quadCap; i++) {
      const b0 = i * 4;
      idx[j++] = b0; idx[j++] = b0 + 1; idx[j++] = b0 + 2;
      idx[j++] = b0; idx[j++] = b0 + 2; idx[j++] = b0 + 3;
    }
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, quadEbo);
    gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, idx, gl.STATIC_DRAW);
    boundEbo = quadEbo;
  }
  let dynIdx = new Uint32Array(1024), eboCap = 0;
  function uploadDynIdx(len) {
    if (boundEbo !== ebo) { gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, ebo); boundEbo = ebo; }
    if (len > eboCap) {
      eboCap = Math.max(len, eboCap ? eboCap * 2 : 1024);
      gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, eboCap * 4, gl.STREAM_DRAW);
    }
    gl.bufferSubData(gl.ELEMENT_ARRAY_BUFFER, 0, dynIdx, 0, len);
  }
  function maskToBits(mask) {
    let m = 0;
    if (mask & 16384) m |= gl.COLOR_BUFFER_BIT;
    if (mask & 256) m |= gl.DEPTH_BUFFER_BIT;
    if (mask & 1024) m |= gl.STENCIL_BUFFER_BIT;
    return m;
  }

  function applyState() {
    if (gpu.depthTest !== st.depthTest) {
      gpu.depthTest = st.depthTest;
      if (st.depthTest) gl.enable(gl.DEPTH_TEST); else gl.disable(gl.DEPTH_TEST);
    }
    if (gpu.depthMask !== st.depthMask) { gpu.depthMask = st.depthMask; gl.depthMask(st.depthMask); }
    if (gpu.depthFunc !== st.depthFunc) { gpu.depthFunc = st.depthFunc; gl.depthFunc(st.depthFunc); }
    if (gpu.stencilTest !== st.stencilTest) {
      gpu.stencilTest = st.stencilTest;
      if (st.stencilTest) gl.enable(gl.STENCIL_TEST); else gl.disable(gl.STENCIL_TEST);
    }
    const wantBlend = st.blendEnabled && st.blendMode !== 0;
    if (gpu.blend !== wantBlend) {
      gpu.blend = wantBlend;
      if (wantBlend) gl.enable(gl.BLEND); else gl.disable(gl.BLEND);
    }
    if (wantBlend && gpu.blendMode !== st.blendMode) {
      gpu.blendMode = st.blendMode;
      switch (st.blendMode) {
        case 2: case 4: case 5: gl.blendFunc(gl.SRC_ALPHA, gl.ONE); break;
        case 3: gl.blendFunc(gl.DST_COLOR, gl.ZERO); break;
        default: gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA);
      }
    }
    if (gpu.scissor !== st.scissor) {
      gpu.scissor = st.scissor;
      if (st.scissor) gl.enable(gl.SCISSOR_TEST); else gl.disable(gl.SCISSOR_TEST);
    }
    if (st.scissor) {
      const r = st.scissorRect;
      if (gpu.sx !== r[0] || gpu.sy !== r[1] || gpu.sw !== r[2] || gpu.sh !== r[3]) {
        gpu.sx = r[0]; gpu.sy = r[1]; gpu.sw = r[2]; gpu.sh = r[3];
        gl.scissor(r[0], r[1], r[2], r[3]);
      }
    }
    if (gpu.cull !== st.cull) {
      gpu.cull = st.cull;
      if (st.cull) gl.enable(gl.CULL_FACE); else gl.disable(gl.CULL_FACE);
    }
    if (st.cull && gpu.cullMode !== st.cullMode) { gpu.cullMode = st.cullMode; gl.cullFace(st.cullMode); }
    if (gpu.mvpDirty) { gl.uniformMatrix4fv(U.mvp, false, st.mvp); gpu.mvpDirty = false; }
    const texObj = (st.tex2d && st.boundTex !== 0) ? st.textures.get(st.boundTex) : null;
    const useTex = texObj ? 1 : 0;
    if (gpu.useTex !== useTex) { gpu.useTex = useTex; gl.uniform1i(U.useTex, useTex); }
    if (texObj && gpu.glTex !== texObj.tex) {
      gpu.glTex = texObj.tex;
      gl.bindTexture(gl.TEXTURE_2D, texObj.tex);
    }
    const at = st.alphaTest ? 1 : 0;
    if (gpu.at !== at) { gpu.at = at; gl.uniform1i(U.at, at); }
    if (at) {
      if (gpu.af !== st.alphaFunc) { gpu.af = st.alphaFunc; gl.uniform1i(U.af, st.alphaFunc); }
      if (gpu.aref !== st.alphaRef) { gpu.aref = st.alphaRef; gl.uniform1f(U.aref, st.alphaRef); }
    }
  }

  function drawBatch(mode, n, src = vertices) {
    if (!n) return;
    st.stats.batches++;
    applyState();
    const floats = n * 9;
    // Stream consecutive draws into separate ranges while the GPU reads earlier draws.
    // Indexed primitives still address vertices from zero.
    const indexed = (mode === 7 && n !== 4) || mode === 8 || mode === 9;
    if (floats > vboCap) {
      vboCap = Math.max(floats, vboCap * 2);
      gl.bufferData(gl.ARRAY_BUFFER, vboCap * 4, gl.STREAM_DRAW);
    }
    if (indexed || cursor + floats > vboCap) cursor = 0;
    const first = cursor / 9;
    gl.bufferSubData(gl.ARRAY_BUFFER, cursor * 4, src, 0, floats);
    cursor += floats;
    let prim;
    switch (mode) {
      case 1: prim = gl.LINES; break;
      case 2: prim = gl.LINE_LOOP; break;
      case 3: prim = gl.LINE_STRIP; break;
      case 4: prim = gl.TRIANGLES; break;
      case 5: prim = gl.TRIANGLE_STRIP; break;
      case 6: prim = gl.TRIANGLE_FAN; break;
      case 7: { // QUADS
        if (n === 4) { prim = gl.TRIANGLE_FAN; break; }
        const q = n >> 2;
        if (!q) return;
        ensureQuads(q);
        if (boundEbo !== quadEbo) { gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, quadEbo); boundEbo = quadEbo; }
        gl.drawElements(gl.TRIANGLES, q * 6, gl.UNSIGNED_INT, 0);
        st.stats.draws++;
        return;
      }
      case 8: { // QUAD_STRIP
        const q = (n - 2) >> 1;
        if (q <= 0) return;
        const len = q * 6;
        if (dynIdx.length < len) dynIdx = new Uint32Array(Math.max(len, dynIdx.length * 2));
        for (let i = 0, j = 0; i < q; i++) { const b0 = i * 2; dynIdx[j++] = b0; dynIdx[j++] = b0 + 1; dynIdx[j++] = b0 + 3; dynIdx[j++] = b0; dynIdx[j++] = b0 + 3; dynIdx[j++] = b0 + 2; }
        uploadDynIdx(len);
        gl.drawElements(gl.TRIANGLES, len, gl.UNSIGNED_INT, 0);
        st.stats.draws++;
        return;
      }
      case 9: { // POLYGON
        const len = Math.max(0, (n - 2) * 3);
        if (!len) return;
        if (dynIdx.length < len) dynIdx = new Uint32Array(Math.max(len, dynIdx.length * 2));
        for (let i = 0, j = 0; i < n - 2; i++) { dynIdx[j++] = 0; dynIdx[j++] = i + 1; dynIdx[j++] = i + 2; }
        uploadDynIdx(len);
        gl.drawElements(gl.TRIANGLES, len, gl.UNSIGNED_INT, 0);
        st.stats.draws++;
        return;
      }
      default: prim = gl.TRIANGLES;
    }
    gl.drawArrays(prim, first, n);
    st.stats.draws++;
  }

  // ---- vertex arrays (kglPointer / kglDrawIndexed) ----
  N.n_kglPointer = (type, data) => { if (data == null) delete st.arrays[type]; else st.arrays[type] = data; };

  N.n_kglDrawIndexed = (mode, start, end, count, type, indices) => {
    const posA = st.arrays[32884], uvA = st.arrays[32888], colA = st.arrays[32886];
    const weights = st.arrays[32889];
    if (!posA) return;
    const idxArr = indices || null;
    const n = Math.max(0, count | 0);
    if (n === 0) return;
    const startI = Math.max(0, start | 0);
    reserve(n * 9);
    const cr = st.color[0], cg = st.color[1], cb = st.color[2], ca = st.color[3];
    const u0 = st.uv[0], v0 = st.uv[1];
    const inv255 = 1 / 255;
    const idxMask = type === 5123 ? 0xFFFF : type === 5121 ? 0xFF : -1;
    let p = 0;
    for (let k = 0; k < n; k++) {
      const ii = startI + k;
      const vi = idxArr ? (idxMask === -1 ? (idxArr[ii] >>> 0) : (idxArr[ii] & idxMask)) : ii;
      const p3 = vi * 3;
      let x = posA[p3], y = posA[p3+1], z = posA[p3+2];
      if (weights) {
        // GetFlix2 stores the palette index and fractional weight in one float.
        let sx = 0, sy = 0, sz = 0, sum = 0;
        for (let j = vi*4; j < vi*4+4; j++) {
          const value = weights[j], index = Math.trunc(value), w = value - index;
          if (!(w > 0) || index >= bones.length) continue;
          const m = bones[index];
          sx += w * (m[0]*x + m[4]*y + m[8]*z + m[12]);
          sy += w * (m[1]*x + m[5]*y + m[9]*z + m[13]);
          sz += w * (m[2]*x + m[6]*y + m[10]*z + m[14]);
          sum += w;
        }
        if (sum > 0) { x = sx/sum; y = sy/sum; z = sz/sum; }
      }
      vertices[p++] = x; vertices[p++] = y; vertices[p++] = z;
      if (colA) {
        const c4 = vi * 4;
        vertices[p++] = (colA[c4] & 255) * inv255;
        vertices[p++] = (colA[c4 + 1] & 255) * inv255;
        vertices[p++] = (colA[c4 + 2] & 255) * inv255;
        vertices[p++] = (colA[c4 + 3] & 255) * inv255;
      } else {
        vertices[p++] = cr; vertices[p++] = cg; vertices[p++] = cb; vertices[p++] = ca;
      }
      if (uvA) {
        const u2 = vi * 2;
        vertices[p++] = uvA[u2]; vertices[p++] = uvA[u2 + 1];
      } else {
        vertices[p++] = u0; vertices[p++] = v0;
      }
    }
    drawBatch(mode, n, vertices);
  };

  // ---- textures ----
  function getTex(id, create) {
    let t = st.textures.get(id);
    if (!t && create) {
      t = { tex: gl.createTexture(), w: 0, h: 0, mag: 9729, min: 9729, loaded: false };
      st.textures.set(id, t);
    }
    return t;
  }
  N.n_kglCreateTexture = () => {
    const id = st.nextTex++;
    const t = getTex(id, true);
    gl.bindTexture(gl.TEXTURE_2D, t.tex);
    gpu.glTex = t.tex;
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.REPEAT);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.REPEAT);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.LINEAR);
    return id;
  };
  N.n_kglDeleteTexture = (id) => {
    const t = st.textures.get(id);
    if (t) {
      if (gpu.glTex === t.tex) gpu.glTex = null;
      gl.deleteTexture(t.tex);
      st.textures.delete(id);
    }
    if (st.boundTex === id) st.boundTex = 0;
  };
  N.n_kglBindTexture = (id) => { st.boundTex = id | 0; st.tex2d = id !== 0; };

  // Pixel conversion -> RGBA Uint8Array
  function toRGBA(pixels, format, type, w, h) {
    const n = w * h;
    if (!pixels) return new Uint8Array(n * 4);
    const u8 = (pixels instanceof Uint8Array || pixels instanceof Int8Array)
      ? new Uint8Array(pixels.buffer, pixels.byteOffset, pixels.byteLength) : null;
    const i32 = (pixels instanceof Int32Array || pixels instanceof Uint32Array)
      ? new Uint32Array(pixels.buffer, pixels.byteOffset, pixels.byteLength / 4) : null;

    const out = new Uint8Array(n * 4);

    if (type === 5121 && u8) { // UNSIGNED_BYTE
      switch (format) {
        case 6408: out.set(u8.subarray(0, n * 4)); return out;             // RGBA
        case 6407: for (let i = 0; i < n; i++) { out[i * 4] = u8[i * 3]; out[i * 4 + 1] = u8[i * 3 + 1]; out[i * 4 + 2] = u8[i * 3 + 2]; out[i * 4 + 3] = 255; } return out;
        case 6409: for (let i = 0; i < n; i++) { const v = u8[i]; out[i * 4] = v; out[i * 4 + 1] = v; out[i * 4 + 2] = v; out[i * 4 + 3] = 255; } return out;
        case 6406: for (let i = 0; i < n; i++) { out[i * 4] = 255; out[i * 4 + 1] = 255; out[i * 4 + 2] = 255; out[i * 4 + 3] = u8[i]; } return out;
        case 6410: for (let i = 0; i < n; i++) { const v = u8[i * 2]; out[i * 4] = v; out[i * 4 + 1] = v; out[i * 4 + 2] = v; out[i * 4 + 3] = u8[i * 2 + 1]; } return out;
        case 32993: for (let i = 0; i < n; i++) { out[i * 4] = u8[i * 4 + 2]; out[i * 4 + 1] = u8[i * 4 + 1]; out[i * 4 + 2] = u8[i * 4]; out[i * 4 + 3] = u8[i * 4 + 3]; } return out;
        default: break;
      }
    }
    if (i32) {
      // 32-bit per pixel types
      for (let i = 0; i < n; i++) {
        const v = i32[i] >>> 0;
        if (format === 32993 && type === 33639) { // BGRA + UNSIGNED_INT_8_8_8_8_REV: 0xAARRGGBB
          out[i * 4] = (v >> 16) & 255; out[i * 4 + 1] = (v >> 8) & 255; out[i * 4 + 2] = v & 255; out[i * 4 + 3] = (v >>> 24) & 255;
        } else if (format === 6408 && type === 32821) { // RGBA + UNSIGNED_INT_8_8_8_8: R in MSB
          out[i * 4] = (v >>> 24) & 255; out[i * 4 + 1] = (v >> 16) & 255; out[i * 4 + 2] = (v >> 8) & 255; out[i * 4 + 3] = v & 255;
        } else if (format === 6408 && type === 33639) { // RGBA + REV: R in LSB
          out[i * 4] = v & 255; out[i * 4 + 1] = (v >> 8) & 255; out[i * 4 + 2] = (v >> 16) & 255; out[i * 4 + 3] = (v >>> 24) & 255;
        } else if (format === 32993 && type === 32821) {
          out[i * 4] = (v >> 8) & 255; out[i * 4 + 1] = (v >> 16) & 255; out[i * 4 + 2] = (v >>> 24) & 255; out[i * 4 + 3] = v & 255;
        } else { // best effort ARGB
          out[i * 4] = (v >> 16) & 255; out[i * 4 + 1] = (v >> 8) & 255; out[i * 4 + 2] = v & 255; out[i * 4 + 3] = (v >>> 24) & 255;
        }
      }
      return out;
    }
    if (pixels instanceof Uint16Array || pixels instanceof Int16Array) {
      const u16 = new Uint16Array(pixels.buffer, pixels.byteOffset, Math.min(pixels.length, n));
      for (let i = 0; i < n; i++) {
        const v = u16[i] & 0xFFFF;
        let r, g, b, a = 255;
        if (type === 33635) { // 565
          r = ((v >> 11) & 31) * 255 / 31; g = ((v >> 5) & 63) * 255 / 63; b = (v & 31) * 255 / 31;
        } else if (type === 33637) { // 4444 rev
          r = ((v >> 12) & 15) * 17; g = ((v >> 8) & 15) * 17; b = ((v >> 4) & 15) * 17; a = (v & 15) * 17;
        } else if (type === 33638) { // 1555 rev
          r = ((v >> 10) & 31) * 255 / 31; g = ((v >> 5) & 31) * 255 / 31; b = (v & 31) * 255 / 31; a = (v & 0x8000) ? 255 : 0;
        } else { r = g = b = 0; }
        out[i * 4] = r; out[i * 4 + 1] = g; out[i * 4 + 2] = b; out[i * 4 + 3] = a;
      }
      return out;
    }
    console.warn('toRGBA unsupported', format, type, pixels && pixels.constructor && pixels.constructor.name);
    return out;
  }

  N.n_kglTexImage2D = (texid, target, level, internalformat, w, h, flags, format, type, pixels) => {
    const t = getTex(texid, true);
    gl.bindTexture(gl.TEXTURE_2D, t.tex);
    const rgba = toRGBA(pixels, format, type, w, h);
    gl.pixelStorei(gl.UNPACK_ALIGNMENT, 4);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA8, w, h, 0, gl.RGBA, gl.UNSIGNED_BYTE, rgba);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, glWrap(st.texStageState.wrapS));
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, glWrap(st.texStageState.wrapT));
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.LINEAR);
    t.w = w; t.h = h; t.loaded = true;
    st.stats.texUploads++;
    gl.bindTexture(gl.TEXTURE_2D, null);
    gpu.glTex = null;
  };

  N.n_kglTexSubImage2D = (target, level, xoff, yoff, w, h, format, type, pixels) => {
    const t = getTex(st.boundTex, false);
    if (!t) return;
    gl.bindTexture(gl.TEXTURE_2D, t.tex);
    const rgba = toRGBA(pixels, format, type, w, h);
    gl.pixelStorei(gl.UNPACK_ALIGNMENT, 4);
    gl.texSubImage2D(gl.TEXTURE_2D, 0, xoff, yoff, w, h, gl.RGBA, gl.UNSIGNED_BYTE, rgba);
    gl.bindTexture(gl.TEXTURE_2D, null);
    gpu.glTex = null;
    st.stats.texUploads++;
  };

  // ---- render-to-texture (FBO) ----
  N.n_kglStartRenderTexture = (texid, x, y, w, h, fmt) => {
    const rw = Math.max(1, w | 0), rh = Math.max(1, h | 0);
    const t = getTex(texid, true);
    if (!t.loaded || t.w !== rw || t.h !== rh) {
      gl.bindTexture(gl.TEXTURE_2D, t.tex);
      gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA8, rw, rh, 0, gl.RGBA, gl.UNSIGNED_BYTE, null);
      gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
      gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
      gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR);
      gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.LINEAR);
      t.w = rw; t.h = rh; t.loaded = true;
    }
    gl.bindTexture(gl.TEXTURE_2D, null);
    gpu.glTex = null;
    if (!st.rttFbo) st.rttFbo = gl.createFramebuffer();
    if (!st.rttRb) st.rttRb = gl.createRenderbuffer();
    gl.bindFramebuffer(gl.FRAMEBUFFER, st.rttFbo);
    gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, t.tex, 0);
    if (st.rttW !== rw || st.rttH !== rh) {
      gl.bindRenderbuffer(gl.RENDERBUFFER, st.rttRb);
      gl.renderbufferStorage(gl.RENDERBUFFER, gl.DEPTH_STENCIL, rw, rh);
      gl.framebufferRenderbuffer(gl.FRAMEBUFFER, gl.DEPTH_STENCIL_ATTACHMENT, gl.RENDERBUFFER, st.rttRb);
      st.rttW = rw; st.rttH = rh;
    }
    if (!st.rttWarned && gl.checkFramebufferStatus(gl.FRAMEBUFFER) !== gl.FRAMEBUFFER_COMPLETE) {
      st.rttWarned = true;
      console.warn('[gl] FBO incomplete:', gl.checkFramebufferStatus(gl.FRAMEBUFFER), rw, rh, fmt);
    }
    st.rtt = { tex: t };
    gl.viewport(0, 0, rw, rh);
  };
  N.n_kglFinishRenderTexture = () => {
    if (st.rtt) {
      gl.bindFramebuffer(gl.FRAMEBUFFER, frame);
      gpu.glTex = null;
      if (st.rtt.tex) st.rtt.tex.loaded = true;
      st.rtt = null;
      gl.viewport(cx, cy, cw, ch);
    }
  };

  // ---- read pixels (screenshots / readback) ----
  N.n_kglReadPixels = (x, y, w, h, format, type, pixels) => {
    const n = w * h;
    const buf = new Uint8Array(n * 4);
    gl.readPixels(x, y, w, h, gl.RGBA, gl.UNSIGNED_BYTE, buf);
    if (pixels instanceof Int32Array || pixels instanceof Uint32Array) {
      const out = new Int32Array(n);
      if (format === 32993 && type === 33639) { // BGRA + REV -> 0xAARRGGBB
        for (let i = 0; i < n; i++) out[i] = (buf[i * 4 + 3] << 24) | (buf[i * 4] << 16) | (buf[i * 4 + 1] << 8) | buf[i * 4 + 2];
      } else { // default RGBA + UNSIGNED_INT_8_8_8_8 -> 0xRRGGBBAA
        for (let i = 0; i < n; i++) out[i] = (buf[i * 4] << 24) | (buf[i * 4 + 1] << 16) | (buf[i * 4 + 2] << 8) | buf[i * 4 + 3];
      }
      pixels.set(out);
    } else if (pixels instanceof Uint8Array || pixels instanceof Int8Array) {
      if (format === 6409) {
        const len = Math.min(n, pixels.length);
        for (let i = 0; i < len; i++) pixels[i] = Math.round(buf[i * 4] * 0.299 + buf[i * 4 + 1] * 0.587 + buf[i * 4 + 2] * 0.114);
      } else {
        pixels.set(new Uint8Array(buf.buffer, 0, Math.min(buf.length, pixels.length)));
      }
    }
  };

  return { gl, N, state: st, stats: st.stats, resize, present };
}
