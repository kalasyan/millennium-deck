// The picture: textured triangles and the GBA frame with its filter, on OpenGL ES 2.
#include "pack.h"
#include <GLES2/gl2.h>
#include <math.h>
#include <stddef.h>
#include <stdio.h>
#include <string.h>
#include <map>
#include <mutex>
#include <vector>

namespace pack {
Settings settings;
static int sW, sH;
static GLuint sTri, sPic, sVbo, sWhite, sPicTex;
static int sPicW, sPicH;
static bool sInit;
struct Tex { GLuint gl; int w, h; };
static std::map<int, Tex> sTex;
static int sNextTex = 1;
static std::mutex sShotLock;
static std::string sShot;

static const char *kVs = "attribute vec2 p;attribute vec4 c;attribute vec2 t;uniform vec2 s;varying vec4 vc;varying "
    "highp vec2 vt;void main(){vc=c;vt=t;gl_Position=vec4(p.x*s.x-1.0,1.0-p.y*s.y,0,1);}";
static const char *kFs = "precision mediump float;varying vec4 vc;varying highp vec2 vt;uniform sampler2D tx;"
    "void main(){gl_FragColor=texture2D(tx,vt)*vc;}";
// sz: the picture's size, px: screen pixels per GBA pixel, f: the filter
static const char *kPicFs = "precision highp float;varying vec4 vc;varying highp vec2 vt;uniform sampler2D tx;"
    "uniform vec2 sz;uniform vec2 px;uniform float f;"
    "vec3 at(vec2 q){return texture2D(tx,(floor(q)+0.5)/sz).rgb;}"
    "bool eq(vec3 a,vec3 b){vec3 d=abs(a-b);return d.r+d.g+d.b<0.02;}"
    "vec3 sharp(vec2 q){vec2 e=fract(q)-0.5;vec2 k=max(px,1.0);vec2 h=0.5-0.5/k;"
    "vec2 o=(e-clamp(e,-h,h))*k;return texture2D(tx,(floor(q)+0.5+o)/sz).rgb;}"
    "void main(){vec2 q=vt*sz;vec3 c;"
    "if(f<0.5)c=sharp(q);"
    "else if(f<1.5)c=texture2D(tx,vt).rgb;"
    "else if(f<2.5){c=sharp(q);vec2 e=abs(fract(q)-0.5);float g=smoothstep(0.36,0.5,max(e.x,e.y));c=c*1.08*(1.0-0.28*g);}"
    "else if(f<3.5){c=sharp(q);float e=abs(fract(q.y)-0.5);c*=1.12-0.42*smoothstep(0.15,0.5,e);}"
    // rounded edges: the corner of a pixel takes its neighbours' colour where both agree (a continuous EPX)
    "else{vec2 d=fract(q)-0.5;vec2 s=vec2(d.x<0.0?-1.0:1.0,d.y<0.0?-1.0:1.0);vec3 m=at(q),"
    "h=at(q+vec2(s.x,0.0)),v=at(q+vec2(0.0,s.y)),oh=at(q-vec2(s.x,0.0)),ov=at(q-vec2(0.0,s.y));c=m;"
    "if(eq(h,v)&&!eq(h,oh)&&!eq(v,ov)&&!eq(m,h)){float w=(abs(d.x)+abs(d.y)-0.5)*min(px.x,px.y);c=mix(m,h,clamp(w+0.5,0.0,1.0));}}"
    "gl_FragColor=vec4(c,1.0);}";

static GLuint program(const char *vs, const char *fs) {
    GLuint p = glCreateProgram();
    const char *src[2] = {vs, fs};
    for (int i = 0; i < 2; i++) {
        GLuint s = glCreateShader(i ? GL_FRAGMENT_SHADER : GL_VERTEX_SHADER);
        GLint ok = 0;
        glShaderSource(s, 1, &src[i], nullptr);
        glCompileShader(s);
        glGetShaderiv(s, GL_COMPILE_STATUS, &ok);
        if (!ok) {
            char msg[1024] = "";
            glGetShaderInfoLog(s, sizeof msg, nullptr, msg);
            log("shader: %s", msg);
        }
        glAttachShader(p, s);
    }
    glBindAttribLocation(p, 0, "p");
    glBindAttribLocation(p, 1, "c");
    glBindAttribLocation(p, 2, "t");
    glLinkProgram(p);
    return p;
}

static GLuint make_tex(int w, int h, const void *px) {
    GLuint t;
    glGenTextures(1, &t);
    glBindTexture(GL_TEXTURE_2D, t);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, px);
    return t;
}

static GLint sTriS, sPicS, sPicSz, sPicPx, sPicF;
static bool ready() {
    if (!gl_acquire(&sW, &sH))
        return false;
    if (!sInit) {
        static const uint32_t white = 0xFFFFFFFF;
        sInit = true;
        sTri = program(kVs, kFs);
        sPic = program(kVs, kPicFs);
        sTriS = glGetUniformLocation(sTri, "s"); // asked once: each question waits for the driver
        sPicS = glGetUniformLocation(sPic, "s"), sPicSz = glGetUniformLocation(sPic, "sz");
        sPicPx = glGetUniformLocation(sPic, "px"), sPicF = glGetUniformLocation(sPic, "f");
        glGenBuffers(1, &sVbo);
        sWhite = make_tex(1, 1, &white);
        glPixelStorei(GL_UNPACK_ALIGNMENT, 4);
        glEnableVertexAttribArray(0), glEnableVertexAttribArray(1), glEnableVertexAttribArray(2);
    }
    return true;
}

int tex_create(int w, int h) {
    if (!ready())
        return 0;
    sTex[sNextTex] = {make_tex(w, h, nullptr), w, h};
    return sNextTex++;
}

static const void *rgba(const void *px, int pitch, int w, int h, bool abgr) {
    static std::vector<uint32_t> tmp;
    tmp.resize((size_t)w * h);
    for (int y = 0; y < h; y++) {
        const uint32_t *s = (const uint32_t *)((const uint8_t *)px + (size_t)y * pitch);
        uint32_t *d = &tmp[(size_t)y * w];
        if (abgr)
            memcpy(d, s, (size_t)w * 4);
        else
            for (int x = 0; x < w; x++)
                d[x] = (s[x] & 0xFF00FF00u) | (s[x] >> 16 & 0xFF) | (s[x] & 0xFF) << 16;
    }
    return tmp.data();
}

void tex_update(int id, int x, int y, int w, int h, const void *px, int pitch, bool abgr) {
    auto it = sTex.find(id);
    if (it == sTex.end() || w <= 0 || h <= 0 || !ready())
        return;
    glBindTexture(GL_TEXTURE_2D, it->second.gl);
    glTexSubImage2D(GL_TEXTURE_2D, 0, x, y, w, h, GL_RGBA, GL_UNSIGNED_BYTE, rgba(px, pitch, w, h, abgr));
}

void tex_free(int id) {
    auto it = sTex.find(id);
    if (it == sTex.end())
        return;
    if (ready())
        glDeleteTextures(1, &it->second.gl);
    sTex.erase(it);
}

static void vertices(const Vertex *v, int n) {
    glBindBuffer(GL_ARRAY_BUFFER, sVbo);
    glBufferData(GL_ARRAY_BUFFER, (GLsizeiptr)(n * sizeof(Vertex)), v, GL_STREAM_DRAW);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, sizeof(Vertex), (void *)0);
    glVertexAttribPointer(1, 4, GL_UNSIGNED_BYTE, GL_TRUE, sizeof(Vertex), (void *)offsetof(Vertex, r));
    glVertexAttribPointer(2, 2, GL_FLOAT, GL_FALSE, sizeof(Vertex), (void *)offsetof(Vertex, u));
    glDrawArrays(GL_TRIANGLES, 0, n);
}

void draw(int tex, int blend, bool linear, const Vertex *v, int n, const int *clip) {
    if (!ready())
        return;
    auto it = sTex.find(tex);
    glUseProgram(sTri);
    glUniform2f(sTriS, 2.0f / sW, 2.0f / sH);
    glBindTexture(GL_TEXTURE_2D, it == sTex.end() ? sWhite : it->second.gl);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, linear ? GL_LINEAR : GL_NEAREST);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, linear ? GL_LINEAR : GL_NEAREST);
    if (blend == BLEND_NONE)
        glDisable(GL_BLEND);
    else {
        glEnable(GL_BLEND);
        if (blend == BLEND_ADD)
            glBlendFunc(GL_SRC_ALPHA, GL_ONE);
        else if (blend == BLEND_MOD)
            glBlendFunc(GL_ZERO, GL_SRC_COLOR);
        else
            glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
    }
    if (clip) {
        glEnable(GL_SCISSOR_TEST);
        glScissor(clip[0], sH - clip[1] - clip[3], clip[2] > 0 ? clip[2] : 0, clip[3] > 0 ? clip[3] : 0);
    }
    vertices(v, n);
    if (clip)
        glDisable(GL_SCISSOR_TEST);
}

Rect frame(int w, int h, int *ow, int *oh) {
    Rect r = {0, 0, (float)w, (float)h};
    if (!ready())
        return *ow = w, *oh = h, r;
    glViewport(0, 0, sW, sH);
    glDisable(GL_SCISSOR_TEST);
    glClearColor(0, 0, 0, 1);
    glClear(GL_COLOR_BUFFER_BIT);
    float k = fminf((float)sW / w, (float)sH / h);
    if (settings.scale == 1 && k >= 1)
        k = floorf(k);
    r.w = settings.scale == 2 ? sW : w * k;
    r.h = settings.scale == 2 ? sH : h * k;
    r.x = floorf((sW - r.w) / 2);
    r.y = settings.align ? 0 : floorf((sH - r.h) / 2);
    *ow = sW, *oh = sH;
    return r;
}

void picture(const uint32_t *argb, int pitch, int w, int h, const Rect &r) {
    if (!ready())
        return;
    int f = settings.filter;
    if (!sPicTex || sPicW != w || sPicH != h) {
        if (sPicTex)
            glDeleteTextures(1, &sPicTex);
        sPicTex = make_tex(w, h, nullptr), sPicW = w, sPicH = h;
    }
    glDisable(GL_BLEND);
    glBindTexture(GL_TEXTURE_2D, sPicTex);
    glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, rgba(argb, pitch, w, h, false));
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, f == 4 ? GL_NEAREST : GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, f == 4 ? GL_NEAREST : GL_LINEAR);
    glUseProgram(sPic);
    glUniform2f(sPicS, 2.0f / sW, 2.0f / sH);
    glUniform2f(sPicSz, (float)w, (float)h);
    glUniform2f(sPicPx, r.w / w, r.h / h);
    glUniform1f(sPicF, (float)f);
    const Vertex a = {r.x, r.y, 255, 255, 255, 255, 0, 0}, b = {r.x + r.w, r.y, 255, 255, 255, 255, 1, 0},
                 c = {r.x, r.y + r.h, 255, 255, 255, 255, 0, 1}, d = {r.x + r.w, r.y + r.h, 255, 255, 255, 255, 1, 1};
    const Vertex v[6] = {a, b, c, c, b, d};
    vertices(v, 6);
}

bool screenshot(const char *path) {
    std::vector<uint8_t> px((size_t)sW * sH * 4);
    glReadPixels(0, 0, sW, sH, GL_RGBA, GL_UNSIGNED_BYTE, px.data());
    for (size_t i = 0; i < px.size(); i += 4) {
        uint8_t t = px[i];
        px[i] = px[i + 2], px[i + 2] = t, px[i + 3] = 255;
    }
    uint8_t h[54] = {'B', 'M'};
    uint32_t size = (uint32_t)px.size(), v[] = {54 + size, 0, 54, 40, (uint32_t)sW, (uint32_t)sH, 1 | 32 << 16, 0, size, 2835, 2835, 0, 0};
    memcpy(h + 2, v, 52);
    FILE *f = fopen(path, "wb");
    if (!f)
        return false;
    fwrite(h, 1, 54, f);
    fwrite(px.data(), 1, px.size(), f); // rows already go bottom-up
    return fclose(f) == 0;
}

void request_shot(const char *path) {
    std::lock_guard<std::mutex> l(sShotLock);
    sShot = path;
}

void present() {
    if (!ready())
        return;
    {
        std::lock_guard<std::mutex> l(sShotLock);
        if (!sShot.empty())
            screenshot(sShot.c_str()), sShot.clear();
    }
    gl_swap();
}
} // namespace pack

std::string PackStart::arg(const std::string &key, const std::string &def) const {
    std::string all = "\n" + args + "\n", k = "\n" + key + "=";
    size_t at = all.find(k);
    if (at == std::string::npos)
        return def;
    at += k.size();
    return all.substr(at, all.find('\n', at) - at);
}
