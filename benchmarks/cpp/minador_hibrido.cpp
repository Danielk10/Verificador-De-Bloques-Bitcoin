// Minador Hibrido Bitcoin en C++20 (Clang + AVX2 8-Lane SIMD + OpenCL 3.0 iGPU)
// Compilable directamente con LLVM/Clang en Windows x64 sin requerir Visual Studio ni Windows SDK.
// Implementa el protocolo real de 80 bytes de Bitcoin (SHA-256 Midstate, precalculo rondas 0..2,
// ventana deslizante de 16 registros y corte temprano en ronda 60: e60 == 0xa41f32e7).

#define __MM_MALLOC_H
#include <stdint.h>
#include <stddef.h>
#include <immintrin.h>

extern "C" {
    int _fltused = 0;

    // --- kernel32.dll ---
    typedef void* HANDLE;
    typedef uint32_t DWORD;
    typedef int32_t BOOL;
    typedef struct {
        uint16_t wProcessorArchitecture;
        uint16_t wReserved;
        DWORD dwPageSize;
        void* lpMinimumApplicationAddress;
        void* lpMaximumApplicationAddress;
        uintptr_t dwActiveProcessorMask;
        DWORD dwNumberOfProcessors;
        DWORD dwProcessorType;
        DWORD dwAllocationGranularity;
        uint16_t wProcessorLevel;
        uint16_t wProcessorRevision;
    } SYSTEM_INFO;

    void ExitProcess(uint32_t code);
    const char* GetCommandLineA(void);
    void GetSystemInfo(SYSTEM_INFO* info);
    HANDLE CreateThread(void* sec, size_t stackSize, DWORD (*start)(void*), void* param, DWORD flags, DWORD* tid);
    BOOL SetThreadPriority(HANDLE hThread, int nPriority);
    DWORD WaitForSingleObject(HANDLE hHandle, DWORD dwMilliseconds);
    DWORD WaitForMultipleObjects(DWORD nCount, const HANDLE* lpHandles, BOOL bWaitAll, DWORD dwMilliseconds);
    BOOL CloseHandle(HANDLE hObject);
    void Sleep(DWORD dwMilliseconds);
    BOOL QueryPerformanceCounter(int64_t* lpPerformanceCount);
    BOOL QueryPerformanceFrequency(int64_t* lpFrequency);

    // --- msvcrt.dll ---
    int printf(const char* fmt, ...);
    int fflush(void* stream);
    void* malloc(size_t sz);
    void free(void* p);
    void* memcpy(void* dst, const void* src, size_t n);
    void* memset(void* dst, int c, size_t n);
    int strcmp(const char* a, const char* b);
    int atoi(const char* s);

    // --- OpenCL.dll ---
    typedef void* cl_platform_id;
    typedef void* cl_device_id;
    typedef void* cl_context;
    typedef void* cl_command_queue;
    typedef void* cl_program;
    typedef void* cl_kernel;
    typedef void* cl_mem;
    typedef int32_t cl_int;
    typedef uint32_t cl_uint;
    typedef uint64_t cl_ulong;

    cl_int clGetPlatformIDs(cl_uint n, cl_platform_id* p, cl_uint* ret);
    cl_int clGetDeviceIDs(cl_platform_id p, cl_ulong type, cl_uint n, cl_device_id* d, cl_uint* ret);
    cl_int clGetDeviceInfo(cl_device_id d, cl_uint param, size_t sz, void* val, size_t* ret);
    cl_context clCreateContext(const intptr_t* props, cl_uint ndev, const cl_device_id* devs, void* cb, void* ud, cl_int* err);
    cl_command_queue clCreateCommandQueueWithProperties(cl_context ctx, cl_device_id dev, const cl_ulong* props, cl_int* err);
    cl_program clCreateProgramWithSource(cl_context ctx, cl_uint count, const char** strings, const size_t* lengths, cl_int* err);
    cl_int clBuildProgram(cl_program prog, cl_uint ndev, const cl_device_id* devs, const char* opts, void* cb, void* ud);
    cl_int clGetProgramBuildInfo(cl_program prog, cl_device_id dev, cl_uint param, size_t sz, void* val, size_t* ret);
    cl_kernel clCreateKernel(cl_program prog, const char* name, cl_int* err);
    cl_mem clCreateBuffer(cl_context ctx, cl_ulong flags, size_t sz, void* host_ptr, cl_int* err);
    cl_int clSetKernelArg(cl_kernel k, cl_uint idx, size_t sz, const void* val);
    cl_int clEnqueueWriteBuffer(cl_command_queue q, cl_mem buf, cl_uint blocking, size_t off, size_t sz, const void* ptr, cl_uint nw, const void* wl, void* ev);
    cl_int clEnqueueNDRangeKernel(cl_command_queue q, cl_kernel k, cl_uint dim, const size_t* goff, const size_t* gsz, const size_t* lsz, cl_uint nw, const void* wl, void* ev);
    cl_int clEnqueueReadBuffer(cl_command_queue q, cl_mem buf, cl_uint blocking, size_t off, size_t sz, void* ptr, cl_uint nw, const void* wl, void* ev);
    cl_int clReleaseMemObject(cl_mem m);
    cl_int clReleaseKernel(cl_kernel k);
    cl_int clReleaseProgram(cl_program p);
    cl_int clReleaseCommandQueue(cl_command_queue q);
    cl_int clReleaseContext(cl_context c);
}

static constexpr uint32_t SHA256_IV[8] = {
    0x6a09e667u, 0xbb67ae85u, 0x3c6ef372u, 0xa54ff53au,
    0x510e527fu, 0x9b05688cu, 0x1f83d9abu, 0x5be0cd19u
};

static constexpr uint32_t K[64] = {
    0x428a2f98u, 0x71374491u, 0xb5c0fbcfu, 0xe9b5dba5u, 0x3956c25bu, 0x59f111f1u, 0x923f82a4u, 0xab1c5ed5u,
    0xd807aa98u, 0x12835b01u, 0x243185beu, 0x550c7dc3u, 0x72be5d74u, 0x80deb1feu, 0x9bdc06a7u, 0xc19bf174u,
    0xe49b69c1u, 0xefbe4786u, 0x0fc19dc6u, 0x240ca1ccu, 0x2de92c6fu, 0x4a7484aau, 0x5cb0a9dcu, 0x76f988dau,
    0x983e5152u, 0xa831c66du, 0xb00327c8u, 0xbf597fc7u, 0xc6e00bf3u, 0xd5a79147u, 0x06ca6351u, 0x14292967u,
    0x27b70a85u, 0x2e1b2138u, 0x4d2c6dfcu, 0x53380d13u, 0x650a7354u, 0x766a0abbu, 0x81c2c92eu, 0x92722c85u,
    0xa2bfe8a1u, 0xa81a664bu, 0xc24b8b70u, 0xc76c51a3u, 0xd192e819u, 0xd6990624u, 0xf40e3585u, 0x106aa070u,
    0x19a4c116u, 0x1e376c08u, 0x2748774cu, 0x34b0bcb5u, 0x391c0cb3u, 0x4ed8aa4au, 0x5b9cca4fu, 0x682e6ff3u,
    0x748f82eeu, 0x78a5636fu, 0x84c87814u, 0x8cc70208u, 0x90befffau, 0xa4506cebu, 0xbef9a3f7u, 0xc67178f2u
};

struct BloqueReal {
    const char* nombre;
    uint32_t altura;
    uint32_t version;
    const char* prevHex;
    const char* merkleHex;
    uint32_t timestamp;
    uint32_t bits;
    uint32_t nonceReal;
    const char* hashEsperado;
};

static const BloqueReal BLOQUES[] = {
    {
        "#0 - Genesis (2009-01-03)", 0, 1u,
        "0000000000000000000000000000000000000000000000000000000000000000",
        "4a5e1e4baab89f3a32518a88c31bc87f618f76673e2cc77ab2127b7afdeda33b",
        1231006505u, 0x1d00ffffu, 2083236893u,
        "000000000019d6689c085ae165831e934ff763ae46a2a6c172b3f1b60a8ce26f"
    },
    {
        "#100000 - Fin de 2010 (2010-12-29)", 100000, 1u,
        "000000000002d01c1fccc21636b607dfd930d31d01c3a62104612a1719011250",
        "f3e94742aca4b5ef85488dc37c06c3282295ffec960994b2c0d5ac2a25a95766",
        1293623863u, 0x1b04864cu, 274148111u,
        "000000000003ba27aa200b1cecaad478d2b00432346c3f1f3986da1afd33e506"
    },
    {
        "#286819 - Blog Righto (2014-02-20)", 286819, 2u,
        "000000000000000117c80378b8da0e33559b5997f2ad55e2f7d18ec1975b9717",
        "871714dcbae6c8193a2bb9b2a69fe1c0440399f38d94b3a0f1b447275a29978a",
        0x53058b35u, 0x19015f53u, 856192328u,
        "0000000000000000e067a478024addfecdc93628978aa52d91fabd4292982a50"
    },
    {
        "#982613 - Actual (2027-01-01)", 982613, 536936448u,
        "00000000000000000000ce90594ec700effa833e88a4a9a3408b43aa960a460e",
        "01377996ba5cf23d4e8110f383e4519a2c298a4fb3eb7907ca9e9724f99499c5",
        1798803706u, 386021594u, 505564663u,
        "0000000000000000000232dbcea47b836bbc3b6f0c44be6044a8265081427d0e"
    }
};

static inline uint32_t rotr32(uint32_t x, uint32_t n) { return (x >> n) | (x << (32u - n)); }
static inline uint32_t bswap32(uint32_t x) { return __builtin_bswap32(x); }

static double tiempoSegundos() {
    static int64_t freq = 0;
    if (freq == 0) QueryPerformanceFrequency(&freq);
    int64_t now = 0;
    QueryPerformanceCounter(&now);
    return (double)now / (double)freq;
}

static uint8_t hexNib(char c) {
    if (c >= '0' && c <= '9') return (uint8_t)(c - '0');
    if (c >= 'a' && c <= 'f') return (uint8_t)(c - 'a' + 10);
    if (c >= 'A' && c <= 'F') return (uint8_t)(c - 'A' + 10);
    return 0;
}

static void hexToBytesRev32(const char* hex, uint8_t out[32]) {
    for (int i = 0; i < 32; i++) {
        uint8_t b = (uint8_t)((hexNib(hex[i * 2]) << 4) | hexNib(hex[i * 2 + 1]));
        out[31 - i] = b;
    }
}

static void bytesToHex32(const uint8_t in[32], char out[65]) {
    static const char* H = "0123456789abcdef";
    for (int i = 0; i < 32; i++) {
        out[i * 2] = H[(in[i] >> 4) & 0xF];
        out[i * 2 + 1] = H[in[i] & 0xF];
    }
    out[64] = '\0';
}

static void putLE32(uint8_t* p, uint32_t v) {
    p[0] = (uint8_t)(v & 0xFFu);
    p[1] = (uint8_t)((v >> 8) & 0xFFu);
    p[2] = (uint8_t)((v >> 16) & 0xFFu);
    p[3] = (uint8_t)((v >> 24) & 0xFFu);
}

static uint32_t getBE32(const uint8_t* p) {
    return ((uint32_t)p[0] << 24) | ((uint32_t)p[1] << 16) | ((uint32_t)p[2] << 8) | (uint32_t)p[3];
}

static void sha256Compress(const uint32_t state[8], const uint32_t blk[16], uint32_t out[8]) {
    uint32_t w[64];
    for (int i = 0; i < 16; i++) w[i] = blk[i];
    for (int i = 16; i < 64; i++) {
        uint32_t s0 = rotr32(w[i - 15], 7) ^ rotr32(w[i - 15], 18) ^ (w[i - 15] >> 3);
        uint32_t s1 = rotr32(w[i - 2], 17) ^ rotr32(w[i - 2], 19) ^ (w[i - 2] >> 10);
        w[i] = w[i - 16] + s0 + w[i - 7] + s1;
    }
    uint32_t a = state[0], b = state[1], c = state[2], d = state[3];
    uint32_t e = state[4], f = state[5], g = state[6], h = state[7];
    for (int i = 0; i < 64; i++) {
        uint32_t S1 = rotr32(e, 6) ^ rotr32(e, 11) ^ rotr32(e, 25);
        uint32_t ch = g ^ (e & (f ^ g));
        uint32_t t1 = h + S1 + ch + K[i] + w[i];
        uint32_t S0 = rotr32(a, 2) ^ rotr32(a, 13) ^ rotr32(a, 22);
        uint32_t maj = (a & b) | (c & (a | b));
        h = g; g = f; f = e; e = d + t1;
        d = c; c = b; b = a; a = t1 + S0 + maj;
    }
    out[0] = state[0] + a; out[1] = state[1] + b; out[2] = state[2] + c; out[3] = state[3] + d;
    out[4] = state[4] + e; out[5] = state[5] + f; out[6] = state[6] + g; out[7] = state[7] + h;
}

static void compactBitsToTargetBE(uint32_t bits, uint8_t target[32]) {
    memset(target, 0, 32);
    int exp = (int)((bits >> 24) & 0xFFu);
    uint32_t mant = bits & 0x00FFFFFFu;
    int pos = 32 - exp;
    if (pos >= 0 && pos < 32) target[pos] = (uint8_t)((mant >> 16) & 0xFFu);
    if (pos + 1 >= 0 && pos + 1 < 32) target[pos + 1] = (uint8_t)((mant >> 8) & 0xFFu);
    if (pos + 2 >= 0 && pos + 2 < 32) target[pos + 2] = (uint8_t)(mant & 0xFFu);
}

struct Trabajo {
    const BloqueReal* bloque;
    uint32_t midstate[8];
    uint32_t w0, w1, w2;
    uint32_t pa, pb, pc, pd, pe, pf, pg, ph;
    uint32_t w16c, w17c;
    uint8_t targetBE[32];

    void init(const BloqueReal* b) {
        bloque = b;
        uint8_t header[80];
        putLE32(header + 0, b->version);
        hexToBytesRev32(b->prevHex, header + 4);
        hexToBytesRev32(b->merkleHex, header + 36);
        putLE32(header + 68, b->timestamp);
        putLE32(header + 72, b->bits);
        putLE32(header + 76, 0u);

        uint32_t chunk0[16];
        for (int i = 0; i < 16; i++) chunk0[i] = getBE32(header + i * 4);
        sha256Compress(SHA256_IV, chunk0, midstate);
        w0 = getBE32(header + 64);
        w1 = getBE32(header + 68);
        w2 = getBE32(header + 72);
        compactBitsToTargetBE(b->bits, targetBE);

        uint32_t a = midstate[0], bb = midstate[1], c = midstate[2], d = midstate[3];
        uint32_t e = midstate[4], f = midstate[5], g = midstate[6], h = midstate[7];
        uint32_t cw[3] = { w0, w1, w2 };
        for (int i = 0; i < 3; i++) {
            uint32_t S1 = rotr32(e, 6) ^ rotr32(e, 11) ^ rotr32(e, 25);
            uint32_t ch = g ^ (e & (f ^ g));
            uint32_t t1 = h + S1 + ch + K[i] + cw[i];
            uint32_t S0 = rotr32(a, 2) ^ rotr32(a, 13) ^ rotr32(a, 22);
            uint32_t maj = (a & bb) | (c & (a | bb));
            h = g; g = f; f = e; e = d + t1;
            d = c; c = bb; bb = a; a = t1 + S0 + maj;
        }
        pa = a; pb = bb; pc = c; pd = d; pe = e; pf = f; pg = g; ph = h;
        uint32_t s0_w1 = rotr32(w1, 7) ^ rotr32(w1, 18) ^ (w1 >> 3);
        w16c = w0 + s0_w1;
        uint32_t s0_w2 = rotr32(w2, 7) ^ rotr32(w2, 18) ^ (w2 >> 3);
        uint32_t s1_640 = rotr32(640u, 17) ^ rotr32(640u, 19) ^ (640u >> 10);
        w17c = w1 + s0_w2 + s1_640;
    }

    bool verificarCompleto(uint32_t nonce, uint8_t hashBE[32]) const {
        uint32_t blk1[16] = { w0, w1, w2, bswap32(nonce), 0x80000000u, 0,0,0,0,0,0,0,0,0,0, 640u };
        uint32_t h1[8];
        sha256Compress(midstate, blk1, h1);
        uint32_t blk2[16] = { h1[0], h1[1], h1[2], h1[3], h1[4], h1[5], h1[6], h1[7],
                              0x80000000u, 0,0,0,0,0,0, 256u };
        uint32_t h2[8];
        sha256Compress(SHA256_IV, blk2, h2);
        // Convertir h2 (orden interno LE) a hash explorador (Big-Endian)
        for (int i = 0; i < 8; i++) {
            uint32_t v = bswap32(h2[7 - i]);
            hashBE[i * 4 + 0] = (uint8_t)((v >> 24) & 0xFFu);
            hashBE[i * 4 + 1] = (uint8_t)((v >> 16) & 0xFFu);
            hashBE[i * 4 + 2] = (uint8_t)((v >> 8) & 0xFFu);
            hashBE[i * 4 + 3] = (uint8_t)(v & 0xFFu);
        }
        for (int i = 0; i < 32; i++) {
            if (hashBE[i] != targetBE[i]) return hashBE[i] < targetBE[i];
        }
        return false;
    }
};

// ==================== MOTOR 1: CPU ESCALAR MIDSTATE ====================

#define SR(a,b,c,d,e,f,g,h,w,k) do { \
    uint32_t S1 = rotr32(e, 6) ^ rotr32(e, 11) ^ rotr32(e, 25); \
    uint32_t ch = g ^ (e & (f ^ g)); \
    uint32_t t1 = h + S1 + ch + (k) + (w); \
    uint32_t S0 = rotr32(a, 2) ^ rotr32(a, 13) ^ rotr32(a, 22); \
    uint32_t maj = (a & b) | (c & (a | b)); \
    d += t1; \
    h = t1 + S0 + maj; \
} while (0)

#define SW_STEP(W, i) (W[(i)&15] = W[(i)&15] \
    + (rotr32(W[((i)+1)&15], 7) ^ rotr32(W[((i)+1)&15], 18) ^ (W[((i)+1)&15] >> 3)) \
    + W[((i)+9)&15] \
    + (rotr32(W[((i)+14)&15], 17) ^ rotr32(W[((i)+14)&15], 19) ^ (W[((i)+14)&15] >> 10)))

static int64_t buscarCpuEscalar(const Trabajo& t, uint64_t start, uint64_t count, volatile int32_t* stopFlag) {
    const uint32_t m0 = t.midstate[0], m1 = t.midstate[1], m2 = t.midstate[2], m3 = t.midstate[3];
    const uint32_t m4 = t.midstate[4], m5 = t.midstate[5], m6 = t.midstate[6], m7 = t.midstate[7];
    const uint64_t end = start + count;

    for (uint64_t n = start; n < end; n++) {
        if (((n - start) & 0xFFFFu) == 0 && stopFlag && __atomic_load_n(stopFlag, __ATOMIC_RELAXED)) return -1;

        uint32_t W[16] = { t.w0, t.w1, t.w2, bswap32((uint32_t)n), 0x80000000u, 0,0,0,0,0,0,0,0,0,0, 640u };
        uint32_t f = t.pa, g = t.pb, h = t.pc, a = t.pd, b = t.pe, c = t.pf, d = t.pg, e = t.ph;

        SR(f,g,h,a,b,c,d,e, W[3], K[3]);
        SR(e,f,g,h,a,b,c,d, 0x80000000u, K[4]);
        SR(d,e,f,g,h,a,b,c, 0u, K[5]);
        SR(c,d,e,f,g,h,a,b, 0u, K[6]);
        SR(b,c,d,e,f,g,h,a, 0u, K[7]);
        SR(a,b,c,d,e,f,g,h, 0u, K[8]);
        SR(h,a,b,c,d,e,f,g, 0u, K[9]);
        SR(g,h,a,b,c,d,e,f, 0u, K[10]);
        SR(f,g,h,a,b,c,d,e, 0u, K[11]);
        SR(e,f,g,h,a,b,c,d, 0u, K[12]);
        SR(d,e,f,g,h,a,b,c, 0u, K[13]);
        SR(c,d,e,f,g,h,a,b, 0u, K[14]);
        SR(b,c,d,e,f,g,h,a, 640u, K[15]);

        W[0] = t.w16c; SR(a,b,c,d,e,f,g,h, W[0], K[16]);
        W[1] = t.w17c; SR(h,a,b,c,d,e,f,g, W[1], K[17]);
        SR(g,h,a,b,c,d,e,f, SW_STEP(W,18), K[18]);
        SR(f,g,h,a,b,c,d,e, SW_STEP(W,19), K[19]);
        SR(e,f,g,h,a,b,c,d, SW_STEP(W,20), K[20]);
        SR(d,e,f,g,h,a,b,c, SW_STEP(W,21), K[21]);
        SR(c,d,e,f,g,h,a,b, SW_STEP(W,22), K[22]);
        SR(b,c,d,e,f,g,h,a, SW_STEP(W,23), K[23]);

        #pragma unroll
        for (int i = 24; i < 64; i += 8) {
            SR(a,b,c,d,e,f,g,h, SW_STEP(W,i+0), K[i+0]);
            SR(h,a,b,c,d,e,f,g, SW_STEP(W,i+1), K[i+1]);
            SR(g,h,a,b,c,d,e,f, SW_STEP(W,i+2), K[i+2]);
            SR(f,g,h,a,b,c,d,e, SW_STEP(W,i+3), K[i+3]);
            SR(e,f,g,h,a,b,c,d, SW_STEP(W,i+4), K[i+4]);
            SR(d,e,f,g,h,a,b,c, SW_STEP(W,i+5), K[i+5]);
            SR(c,d,e,f,g,h,a,b, SW_STEP(W,i+6), K[i+6]);
            SR(b,c,d,e,f,g,h,a, SW_STEP(W,i+7), K[i+7]);
        }

        W[0] = m0 + a; W[1] = m1 + b; W[2] = m2 + c; W[3] = m3 + d;
        W[4] = m4 + e; W[5] = m5 + f; W[6] = m6 + g; W[7] = m7 + h;
        W[8] = 0x80000000u; W[9] = 0; W[10] = 0; W[11] = 0; W[12] = 0; W[13] = 0; W[14] = 0; W[15] = 256u;

        a = SHA256_IV[0]; b = SHA256_IV[1]; c = SHA256_IV[2]; d = SHA256_IV[3];
        e = SHA256_IV[4]; f = SHA256_IV[5]; g = SHA256_IV[6]; h = SHA256_IV[7];

        SR(a,b,c,d,e,f,g,h, W[0], K[0]);
        SR(h,a,b,c,d,e,f,g, W[1], K[1]);
        SR(g,h,a,b,c,d,e,f, W[2], K[2]);
        SR(f,g,h,a,b,c,d,e, W[3], K[3]);
        SR(e,f,g,h,a,b,c,d, W[4], K[4]);
        SR(d,e,f,g,h,a,b,c, W[5], K[5]);
        SR(c,d,e,f,g,h,a,b, W[6], K[6]);
        SR(b,c,d,e,f,g,h,a, W[7], K[7]);
        SR(a,b,c,d,e,f,g,h, 0x80000000u, K[8]);
        SR(h,a,b,c,d,e,f,g, 0u, K[9]);
        SR(g,h,a,b,c,d,e,f, 0u, K[10]);
        SR(f,g,h,a,b,c,d,e, 0u, K[11]);
        SR(e,f,g,h,a,b,c,d, 0u, K[12]);
        SR(d,e,f,g,h,a,b,c, 0u, K[13]);
        SR(c,d,e,f,g,h,a,b, 0u, K[14]);
        SR(b,c,d,e,f,g,h,a, 256u, K[15]);

        #pragma unroll
        for (int i = 16; i < 56; i += 8) {
            SR(a,b,c,d,e,f,g,h, SW_STEP(W,i+0), K[i+0]);
            SR(h,a,b,c,d,e,f,g, SW_STEP(W,i+1), K[i+1]);
            SR(g,h,a,b,c,d,e,f, SW_STEP(W,i+2), K[i+2]);
            SR(f,g,h,a,b,c,d,e, SW_STEP(W,i+3), K[i+3]);
            SR(e,f,g,h,a,b,c,d, SW_STEP(W,i+4), K[i+4]);
            SR(d,e,f,g,h,a,b,c, SW_STEP(W,i+5), K[i+5]);
            SR(c,d,e,f,g,h,a,b, SW_STEP(W,i+6), K[i+6]);
            SR(b,c,d,e,f,g,h,a, SW_STEP(W,i+7), K[i+7]);
        }

        SR(a,b,c,d,e,f,g,h, SW_STEP(W,56), K[56]);
        SR(h,a,b,c,d,e,f,g, SW_STEP(W,57), K[57]);
        SR(g,h,a,b,c,d,e,f, SW_STEP(W,58), K[58]);
        SR(f,g,h,a,b,c,d,e, SW_STEP(W,59), K[59]);
        {
            uint32_t w60 = SW_STEP(W, 60);
            uint32_t S1 = rotr32(a, 6) ^ rotr32(a, 11) ^ rotr32(a, 25);
            uint32_t ch = c ^ (a & (b ^ c));
            uint32_t t1 = d + S1 + ch + K[60] + w60;
            if (h + t1 == 0xa41f32e7u) {
                uint8_t hBE[32];
                if (t.verificarCompleto((uint32_t)n, hBE)) return (int64_t)n;
            }
        }
    }
    return -1;
}

// ==================== MOTOR 2: CPU AVX2 8-LANE SIMD NATIVO (<immintrin.h>) ====================

static __attribute__((always_inline)) inline __m256i v_rotr(__m256i v, int n) {
    return _mm256_or_si256(_mm256_srli_epi32(v, n), _mm256_slli_epi32(v, 32 - n));
}

#define VR(a,b,c,d,e,f,g,h,w,k) do { \
    __m256i S1 = _mm256_xor_si256(_mm256_xor_si256(v_rotr(e, 6), v_rotr(e, 11)), v_rotr(e, 25)); \
    __m256i ch = _mm256_xor_si256(_mm256_and_si256(e, f), _mm256_andnot_si256(e, g)); \
    __m256i t1 = _mm256_add_epi32(_mm256_add_epi32(_mm256_add_epi32(h, S1), ch), _mm256_add_epi32(w, _mm256_set1_epi32((int)(k)))); \
    __m256i S0 = _mm256_xor_si256(_mm256_xor_si256(v_rotr(a, 2), v_rotr(a, 13)), v_rotr(a, 22)); \
    __m256i maj = _mm256_or_si256(_mm256_and_si256(a, b), _mm256_and_si256(c, _mm256_or_si256(a, b))); \
    d = _mm256_add_epi32(d, t1); \
    h = _mm256_add_epi32(_mm256_add_epi32(t1, S0), maj); \
} while (0)

#define VR_CONST(a,b,c,d,e,f,g,h,wk) do { \
    __m256i S1 = _mm256_xor_si256(_mm256_xor_si256(v_rotr(e, 6), v_rotr(e, 11)), v_rotr(e, 25)); \
    __m256i ch = _mm256_xor_si256(_mm256_and_si256(e, f), _mm256_andnot_si256(e, g)); \
    __m256i t1 = _mm256_add_epi32(_mm256_add_epi32(_mm256_add_epi32(h, S1), ch), _mm256_set1_epi32((int)(wk))); \
    __m256i S0 = _mm256_xor_si256(_mm256_xor_si256(v_rotr(a, 2), v_rotr(a, 13)), v_rotr(a, 22)); \
    __m256i maj = _mm256_or_si256(_mm256_and_si256(a, b), _mm256_and_si256(c, _mm256_or_si256(a, b))); \
    d = _mm256_add_epi32(d, t1); \
    h = _mm256_add_epi32(_mm256_add_epi32(t1, S0), maj); \
} while (0)

#define VW_STEP(W, i) (W[(i)&15] = _mm256_add_epi32( \
    _mm256_add_epi32(W[(i)&15], \
        _mm256_xor_si256(_mm256_xor_si256(v_rotr(W[((i)+1)&15], 7), v_rotr(W[((i)+1)&15], 18)), _mm256_srli_epi32(W[((i)+1)&15], 3))), \
    _mm256_add_epi32(W[((i)+9)&15], \
        _mm256_xor_si256(_mm256_xor_si256(v_rotr(W[((i)+14)&15], 17), v_rotr(W[((i)+14)&15], 19)), _mm256_srli_epi32(W[((i)+14)&15], 10)))))

static int64_t buscarCpuAvx2(const Trabajo& t, uint64_t start, uint64_t count, volatile int32_t* stopFlag) {
    const __m256i vOff = _mm256_setr_epi32(0, 1, 2, 3, 4, 5, 6, 7);
    const __m256i vBswapMask = _mm256_setr_epi8(
        3,2,1,0, 7,6,5,4, 11,10,9,8, 15,14,13,12,
        3,2,1,0, 7,6,5,4, 11,10,9,8, 15,14,13,12);
    const __m256i vM0 = _mm256_set1_epi32((int)t.midstate[0]);
    const __m256i vM1 = _mm256_set1_epi32((int)t.midstate[1]);
    const __m256i vM2 = _mm256_set1_epi32((int)t.midstate[2]);
    const __m256i vM3 = _mm256_set1_epi32((int)t.midstate[3]);
    const __m256i vM4 = _mm256_set1_epi32((int)t.midstate[4]);
    const __m256i vM5 = _mm256_set1_epi32((int)t.midstate[5]);
    const __m256i vM6 = _mm256_set1_epi32((int)t.midstate[6]);
    const __m256i vM7 = _mm256_set1_epi32((int)t.midstate[7]);
    const __m256i vCheck = _mm256_set1_epi32((int)0xa41f32e7u);
    const __m256i vZero = _mm256_setzero_si256();

    const uint64_t end = start + count;
    for (uint64_t n = start; n < end; n += 8) {
        if (((n - start) & 0xFFFFu) == 0 && stopFlag && __atomic_load_n(stopFlag, __ATOMIC_RELAXED)) return -1;

        __m256i W[16];
        W[0] = _mm256_set1_epi32((int)t.w0);
        W[1] = _mm256_set1_epi32((int)t.w1);
        W[2] = _mm256_set1_epi32((int)t.w2);
        W[3] = _mm256_shuffle_epi8(_mm256_add_epi32(_mm256_set1_epi32((int)n), vOff), vBswapMask);
        W[4] = _mm256_set1_epi32((int)0x80000000u);
        W[5] = vZero; W[6] = vZero; W[7] = vZero; W[8] = vZero; W[9] = vZero;
        W[10] = vZero; W[11] = vZero; W[12] = vZero; W[13] = vZero; W[14] = vZero;
        W[15] = _mm256_set1_epi32(640);

        __m256i f = _mm256_set1_epi32((int)t.pa);
        __m256i g = _mm256_set1_epi32((int)t.pb);
        __m256i h = _mm256_set1_epi32((int)t.pc);
        __m256i a = _mm256_set1_epi32((int)t.pd);
        __m256i b = _mm256_set1_epi32((int)t.pe);
        __m256i c = _mm256_set1_epi32((int)t.pf);
        __m256i d = _mm256_set1_epi32((int)t.pg);
        __m256i e = _mm256_set1_epi32((int)t.ph);

        VR(f,g,h,a,b,c,d,e, W[3], K[3]);
        VR_CONST(e,f,g,h,a,b,c,d, 0x80000000u + K[4]);
        VR_CONST(d,e,f,g,h,a,b,c, K[5]);
        VR_CONST(c,d,e,f,g,h,a,b, K[6]);
        VR_CONST(b,c,d,e,f,g,h,a, K[7]);
        VR_CONST(a,b,c,d,e,f,g,h, K[8]);
        VR_CONST(h,a,b,c,d,e,f,g, K[9]);
        VR_CONST(g,h,a,b,c,d,e,f, K[10]);
        VR_CONST(f,g,h,a,b,c,d,e, K[11]);
        VR_CONST(e,f,g,h,a,b,c,d, K[12]);
        VR_CONST(d,e,f,g,h,a,b,c, K[13]);
        VR_CONST(c,d,e,f,g,h,a,b, K[14]);
        VR_CONST(b,c,d,e,f,g,h,a, 640u + K[15]);

        W[0] = _mm256_set1_epi32((int)t.w16c); VR_CONST(a,b,c,d,e,f,g,h, t.w16c + K[16]);
        W[1] = _mm256_set1_epi32((int)t.w17c); VR_CONST(h,a,b,c,d,e,f,g, t.w17c + K[17]);
        VR(g,h,a,b,c,d,e,f, VW_STEP(W,18), K[18]);
        VR(f,g,h,a,b,c,d,e, VW_STEP(W,19), K[19]);
        VR(e,f,g,h,a,b,c,d, VW_STEP(W,20), K[20]);
        VR(d,e,f,g,h,a,b,c, VW_STEP(W,21), K[21]);
        VR(c,d,e,f,g,h,a,b, VW_STEP(W,22), K[22]);
        VR(b,c,d,e,f,g,h,a, VW_STEP(W,23), K[23]);

        #pragma unroll
        for (int i = 24; i < 64; i += 8) {
            VR(a,b,c,d,e,f,g,h, VW_STEP(W,i+0), K[i+0]);
            VR(h,a,b,c,d,e,f,g, VW_STEP(W,i+1), K[i+1]);
            VR(g,h,a,b,c,d,e,f, VW_STEP(W,i+2), K[i+2]);
            VR(f,g,h,a,b,c,d,e, VW_STEP(W,i+3), K[i+3]);
            VR(e,f,g,h,a,b,c,d, VW_STEP(W,i+4), K[i+4]);
            VR(d,e,f,g,h,a,b,c, VW_STEP(W,i+5), K[i+5]);
            VR(c,d,e,f,g,h,a,b, VW_STEP(W,i+6), K[i+6]);
            VR(b,c,d,e,f,g,h,a, VW_STEP(W,i+7), K[i+7]);
        }

        W[0] = _mm256_add_epi32(vM0, a); W[1] = _mm256_add_epi32(vM1, b);
        W[2] = _mm256_add_epi32(vM2, c); W[3] = _mm256_add_epi32(vM3, d);
        W[4] = _mm256_add_epi32(vM4, e); W[5] = _mm256_add_epi32(vM5, f);
        W[6] = _mm256_add_epi32(vM6, g); W[7] = _mm256_add_epi32(vM7, h);
        W[8] = _mm256_set1_epi32((int)0x80000000u);
        W[9] = vZero; W[10] = vZero; W[11] = vZero; W[12] = vZero; W[13] = vZero; W[14] = vZero;
        W[15] = _mm256_set1_epi32(256);

        a = _mm256_set1_epi32((int)SHA256_IV[0]); b = _mm256_set1_epi32((int)SHA256_IV[1]);
        c = _mm256_set1_epi32((int)SHA256_IV[2]); d = _mm256_set1_epi32((int)SHA256_IV[3]);
        e = _mm256_set1_epi32((int)SHA256_IV[4]); f = _mm256_set1_epi32((int)SHA256_IV[5]);
        g = _mm256_set1_epi32((int)SHA256_IV[6]); h = _mm256_set1_epi32((int)SHA256_IV[7]);

        VR(a,b,c,d,e,f,g,h, W[0], K[0]);
        VR(h,a,b,c,d,e,f,g, W[1], K[1]);
        VR(g,h,a,b,c,d,e,f, W[2], K[2]);
        VR(f,g,h,a,b,c,d,e, W[3], K[3]);
        VR(e,f,g,h,a,b,c,d, W[4], K[4]);
        VR(d,e,f,g,h,a,b,c, W[5], K[5]);
        VR(c,d,e,f,g,h,a,b, W[6], K[6]);
        VR(b,c,d,e,f,g,h,a, W[7], K[7]);
        VR_CONST(a,b,c,d,e,f,g,h, 0x80000000u + K[8]);
        VR_CONST(h,a,b,c,d,e,f,g, K[9]);
        VR_CONST(g,h,a,b,c,d,e,f, K[10]);
        VR_CONST(f,g,h,a,b,c,d,e, K[11]);
        VR_CONST(e,f,g,h,a,b,c,d, K[12]);
        VR_CONST(d,e,f,g,h,a,b,c, K[13]);
        VR_CONST(c,d,e,f,g,h,a,b, K[14]);
        VR_CONST(b,c,d,e,f,g,h,a, 256u + K[15]);

        #pragma unroll
        for (int i = 16; i < 56; i += 8) {
            VR(a,b,c,d,e,f,g,h, VW_STEP(W,i+0), K[i+0]);
            VR(h,a,b,c,d,e,f,g, VW_STEP(W,i+1), K[i+1]);
            VR(g,h,a,b,c,d,e,f, VW_STEP(W,i+2), K[i+2]);
            VR(f,g,h,a,b,c,d,e, VW_STEP(W,i+3), K[i+3]);
            VR(e,f,g,h,a,b,c,d, VW_STEP(W,i+4), K[i+4]);
            VR(d,e,f,g,h,a,b,c, VW_STEP(W,i+5), K[i+5]);
            VR(c,d,e,f,g,h,a,b, VW_STEP(W,i+6), K[i+6]);
            VR(b,c,d,e,f,g,h,a, VW_STEP(W,i+7), K[i+7]);
        }

        VR(a,b,c,d,e,f,g,h, VW_STEP(W,56), K[56]);
        VR(h,a,b,c,d,e,f,g, VW_STEP(W,57), K[57]);
        VR(g,h,a,b,c,d,e,f, VW_STEP(W,58), K[58]);
        VR(f,g,h,a,b,c,d,e, VW_STEP(W,59), K[59]);
        {
            __m256i w60 = VW_STEP(W, 60);
            __m256i S1 = _mm256_xor_si256(_mm256_xor_si256(v_rotr(a, 6), v_rotr(a, 11)), v_rotr(a, 25));
            __m256i ch = _mm256_xor_si256(_mm256_and_si256(a, b), _mm256_andnot_si256(a, c));
            __m256i t1 = _mm256_add_epi32(_mm256_add_epi32(_mm256_add_epi32(d, S1), ch), _mm256_add_epi32(w60, _mm256_set1_epi32((int)K[60])));
            __m256i e60 = _mm256_add_epi32(h, t1);
            int mask = _mm256_movemask_epi8(_mm256_cmpeq_epi32(e60, vCheck));
            if (mask != 0) {
                for (int lane = 0; lane < 8; lane++) {
                    if (mask & (1 << (lane * 4))) {
                        uint64_t cand = n + (uint64_t)lane;
                        if (cand < end && cand <= 0xFFFFFFFFULL) {
                            uint8_t hBE[32];
                            if (t.verificarCompleto((uint32_t)cand, hBE)) return (int64_t)cand;
                        }
                    }
                }
            }
        }
    }
    return -1;
}

// ==================== MOTOR 3: iGPU OPENCL 3.0 (INTEL UHD 630) ====================

static const char* OPENCL_SRC = R"CLC(
__constant uint K[64] = {
    0x428a2f98u, 0x71374491u, 0xb5c0fbcfu, 0xe9b5dba5u, 0x3956c25bu, 0x59f111f1u, 0x923f82a4u, 0xab1c5ed5u,
    0xd807aa98u, 0x12835b01u, 0x243185beu, 0x550c7dc3u, 0x72be5d74u, 0x80deb1feu, 0x9bdc06a7u, 0xc19bf174u,
    0xe49b69c1u, 0xefbe4786u, 0x0fc19dc6u, 0x240ca1ccu, 0x2de92c6fu, 0x4a7484aau, 0x5cb0a9dcu, 0x76f988dau,
    0x983e5152u, 0xa831c66du, 0xb00327c8u, 0xbf597fc7u, 0xc6e00bf3u, 0xd5a79147u, 0x06ca6351u, 0x14292967u,
    0x27b70a85u, 0x2e1b2138u, 0x4d2c6dfcu, 0x53380d13u, 0x650a7354u, 0x766a0abbu, 0x81c2c92eu, 0x92722c85u,
    0xa2bfe8a1u, 0xa81a664bu, 0xc24b8b70u, 0xc76c51a3u, 0xd192e819u, 0xd6990624u, 0xf40e3585u, 0x106aa070u,
    0x19a4c116u, 0x1e376c08u, 0x2748774cu, 0x34b0bcb5u, 0x391c0cb3u, 0x4ed8aa4au, 0x5b9cca4fu, 0x682e6ff3u,
    0x748f82eeu, 0x78a5636fu, 0x84c87814u, 0x8cc70208u, 0x90befffau, 0xa4506cebu, 0xbef9a3f7u, 0xc67178f2u
};
inline uint rotr32(uint x, uint n) { return rotate(x, 32u - n); }
inline uint bswap32(uint x) {
    return ((x & 0x000000FFu) << 24) | ((x & 0x0000FF00u) << 8)
         | ((x & 0x00FF0000u) >> 8)  | ((x & 0xFF000000u) >> 24);
}
inline uint s0f(uint x) { return rotr32(x, 7u) ^ rotr32(x, 18u) ^ (x >> 3); }
inline uint s1f(uint x) { return rotr32(x, 17u) ^ rotr32(x, 19u) ^ (x >> 10); }
#define R(a,b,c,d,e,f,g,h,w,k) { \
    uint S1 = rotr32(e, 6u) ^ rotr32(e, 11u) ^ rotr32(e, 25u); \
    uint ch = bitselect(g, f, e); \
    uint t1 = h + S1 + ch + k + w; \
    uint S0 = rotr32(a, 2u) ^ rotr32(a, 13u) ^ rotr32(a, 22u); \
    uint maj = bitselect(a, b, c ^ a); \
    d += t1; h = t1 + S0 + maj; \
}
#define W_STEP(W, i) (W[(i)&15] = W[(i)&15] + s0f(W[((i)+1)&15]) + W[((i)+9)&15] + s1f(W[((i)+14)&15]))
__kernel void mine_btc(
    uint m0, uint m1, uint m2, uint m3, uint m4, uint m5, uint m6, uint m7,
    uint pa, uint pb, uint pc, uint pd, uint pe, uint pf, uint pg, uint ph,
    uint w0, uint w1, uint w2, uint w16c, uint w17c,
    uint startNonce, __global uint *outFoundCount, __global uint *outNonces
) {
    uint nonce = startNonce + get_global_id(0);
    uint W[16];
    W[0] = w0; W[1] = w1; W[2] = w2; W[3] = bswap32(nonce); W[4] = 0x80000000u;
    W[5]=0u; W[6]=0u; W[7]=0u; W[8]=0u; W[9]=0u; W[10]=0u; W[11]=0u; W[12]=0u; W[13]=0u; W[14]=0u; W[15]=640u;
    uint f = pa, g = pb, h = pc, a = pd, b = pe, c = pf, d = pg, e = ph;
    R(f,g,h,a,b,c,d,e, W[3], K[3]);
    R(e,f,g,h,a,b,c,d, W[4], K[4]);
    R(d,e,f,g,h,a,b,c, 0u, K[5]); R(c,d,e,f,g,h,a,b, 0u, K[6]); R(b,c,d,e,f,g,h,a, 0u, K[7]);
    R(a,b,c,d,e,f,g,h, 0u, K[8]); R(h,a,b,c,d,e,f,g, 0u, K[9]); R(g,h,a,b,c,d,e,f, 0u, K[10]);
    R(f,g,h,a,b,c,d,e, 0u, K[11]); R(e,f,g,h,a,b,c,d, 0u, K[12]); R(d,e,f,g,h,a,b,c, 0u, K[13]);
    R(c,d,e,f,g,h,a,b, 0u, K[14]); R(b,c,d,e,f,g,h,a, 640u, K[15]);
    W[0] = w16c; R(a,b,c,d,e,f,g,h, W[0], K[16]);
    W[1] = w17c; R(h,a,b,c,d,e,f,g, W[1], K[17]);
    R(g,h,a,b,c,d,e,f, W_STEP(W,18), K[18]); R(f,g,h,a,b,c,d,e, W_STEP(W,19), K[19]);
    R(e,f,g,h,a,b,c,d, W_STEP(W,20), K[20]); R(d,e,f,g,h,a,b,c, W_STEP(W,21), K[21]);
    R(c,d,e,f,g,h,a,b, W_STEP(W,22), K[22]); R(b,c,d,e,f,g,h,a, W_STEP(W,23), K[23]);
    #pragma unroll
    for (int i = 24; i < 64; i += 8) {
        R(a,b,c,d,e,f,g,h, W_STEP(W,i+0), K[i+0]); R(h,a,b,c,d,e,f,g, W_STEP(W,i+1), K[i+1]);
        R(g,h,a,b,c,d,e,f, W_STEP(W,i+2), K[i+2]); R(f,g,h,a,b,c,d,e, W_STEP(W,i+3), K[i+3]);
        R(e,f,g,h,a,b,c,d, W_STEP(W,i+4), K[i+4]); R(d,e,f,g,h,a,b,c, W_STEP(W,i+5), K[i+5]);
        R(c,d,e,f,g,h,a,b, W_STEP(W,i+6), K[i+6]); R(b,c,d,e,f,g,h,a, W_STEP(W,i+7), K[i+7]);
    }
    W[0]=m0+a; W[1]=m1+b; W[2]=m2+c; W[3]=m3+d; W[4]=m4+e; W[5]=m5+f; W[6]=m6+g; W[7]=m7+h;
    W[8]=0x80000000u; W[9]=0u; W[10]=0u; W[11]=0u; W[12]=0u; W[13]=0u; W[14]=0u; W[15]=256u;
    a=0x6a09e667u; b=0xbb67ae85u; c=0x3c6ef372u; d=0xa54ff53au;
    e=0x510e527fu; f=0x9b05688cu; g=0x1f83d9abu; h=0x5be0cd19u;
    R(a,b,c,d,e,f,g,h, W[0], K[0]); R(h,a,b,c,d,e,f,g, W[1], K[1]);
    R(g,h,a,b,c,d,e,f, W[2], K[2]); R(f,g,h,a,b,c,d,e, W[3], K[3]);
    R(e,f,g,h,a,b,c,d, W[4], K[4]); R(d,e,f,g,h,a,b,c, W[5], K[5]);
    R(c,d,e,f,g,h,a,b, W[6], K[6]); R(b,c,d,e,f,g,h,a, W[7], K[7]);
    R(a,b,c,d,e,f,g,h, 0x80000000u, K[8]); R(h,a,b,c,d,e,f,g, 0u, K[9]);
    R(g,h,a,b,c,d,e,f, 0u, K[10]); R(f,g,h,a,b,c,d,e, 0u, K[11]);
    R(e,f,g,h,a,b,c,d, 0u, K[12]); R(d,e,f,g,h,a,b,c, 0u, K[13]);
    R(c,d,e,f,g,h,a,b, 0u, K[14]); R(b,c,d,e,f,g,h,a, 256u, K[15]);
    #pragma unroll
    for (int i = 16; i < 56; i += 8) {
        R(a,b,c,d,e,f,g,h, W_STEP(W,i+0), K[i+0]); R(h,a,b,c,d,e,f,g, W_STEP(W,i+1), K[i+1]);
        R(g,h,a,b,c,d,e,f, W_STEP(W,i+2), K[i+2]); R(f,g,h,a,b,c,d,e, W_STEP(W,i+3), K[i+3]);
        R(e,f,g,h,a,b,c,d, W_STEP(W,i+4), K[i+4]); R(d,e,f,g,h,a,b,c, W_STEP(W,i+5), K[i+5]);
        R(c,d,e,f,g,h,a,b, W_STEP(W,i+6), K[i+6]); R(b,c,d,e,f,g,h,a, W_STEP(W,i+7), K[i+7]);
    }
    R(a,b,c,d,e,f,g,h, W_STEP(W,56), K[56]); R(h,a,b,c,d,e,f,g, W_STEP(W,57), K[57]);
    R(g,h,a,b,c,d,e,f, W_STEP(W,58), K[58]); R(f,g,h,a,b,c,d,e, W_STEP(W,59), K[59]);
    {
        uint w60 = W_STEP(W, 60);
        uint S1 = rotr32(a, 6u) ^ rotr32(a, 11u) ^ rotr32(a, 25u);
        uint ch = bitselect(c, b, a);
        uint t1 = d + S1 + ch + K[60] + w60;
        if (h + t1 == 0xa41f32e7u) {
            uint idx = atomic_inc(outFoundCount);
            if (idx < 64u) outNonces[idx] = nonce;
        }
    }
}
)CLC";

struct MotorGpu {
    char deviceName[256];
    uint32_t computeUnits;
    uint32_t maxClockMHz;
    cl_context ctx;
    cl_command_queue queue;
    cl_program prog;
    cl_kernel kernel;
    cl_mem bufCount;
    cl_mem bufNonces;

    bool init() {
        cl_uint np = 0;
        if (clGetPlatformIDs(0, nullptr, &np) != 0 || np == 0) return false;
        cl_platform_id plats[8];
        if (np > 8) np = 8;
        clGetPlatformIDs(np, plats, nullptr);

        cl_device_id dev = nullptr;
        for (cl_uint i = 0; i < np && !dev; i++) {
            cl_uint nd = 0;
            if (clGetDeviceIDs(plats[i], 4ULL, 0, nullptr, &nd) == 0 && nd > 0) {
                clGetDeviceIDs(plats[i], 4ULL, 1, &dev, nullptr);
            }
        }
        if (!dev) return false;

        clGetDeviceInfo(dev, 0x102Bu, sizeof(deviceName), deviceName, nullptr);
        clGetDeviceInfo(dev, 0x1002u, sizeof(computeUnits), &computeUnits, nullptr);
        clGetDeviceInfo(dev, 0x100Cu, sizeof(maxClockMHz), &maxClockMHz, nullptr);

        cl_int err = 0;
        ctx = clCreateContext(nullptr, 1, &dev, nullptr, nullptr, &err);
        if (err != 0) return false;
        queue = clCreateCommandQueueWithProperties(ctx, dev, nullptr, &err);
        if (err != 0) return false;
        prog = clCreateProgramWithSource(ctx, 1, &OPENCL_SRC, nullptr, &err);
        if (err != 0) return false;
        err = clBuildProgram(prog, 1, &dev, "-cl-mad-enable", nullptr, nullptr);
        if (err != 0) {
            char* log = (char*)malloc(8192);
            if (log) {
                clGetProgramBuildInfo(prog, dev, 0x1183u, 8192, log, nullptr);
                printf("Error OpenCL (%d):\n%s\n", err, log);
                free(log);
            }
            return false;
        }
        kernel = clCreateKernel(prog, "mine_btc", &err);
        if (err != 0) return false;
        bufCount = clCreateBuffer(ctx, 1ULL, 4, nullptr, &err);
        bufNonces = clCreateBuffer(ctx, 1ULL, 64 * 4, nullptr, &err);
        clSetKernelArg(kernel, 22, sizeof(cl_mem), &bufCount);
        clSetKernelArg(kernel, 23, sizeof(cl_mem), &bufNonces);
        return true;
    }

    void preparar(const Trabajo& t) {
        for (int i = 0; i < 8; i++) clSetKernelArg(kernel, (cl_uint)i, 4, &t.midstate[i]);
        clSetKernelArg(kernel, 8, 4, &t.pa); clSetKernelArg(kernel, 9, 4, &t.pb);
        clSetKernelArg(kernel, 10, 4, &t.pc); clSetKernelArg(kernel, 11, 4, &t.pd);
        clSetKernelArg(kernel, 12, 4, &t.pe); clSetKernelArg(kernel, 13, 4, &t.pf);
        clSetKernelArg(kernel, 14, 4, &t.pg); clSetKernelArg(kernel, 15, 4, &t.ph);
        clSetKernelArg(kernel, 16, 4, &t.w0); clSetKernelArg(kernel, 17, 4, &t.w1);
        clSetKernelArg(kernel, 18, 4, &t.w2); clSetKernelArg(kernel, 19, 4, &t.w16c);
        clSetKernelArg(kernel, 20, 4, &t.w17c);
    }

    int64_t ejecutarLote(const Trabajo& t, uint32_t startNonce, size_t batchSize) {
        clSetKernelArg(kernel, 21, 4, &startNonce);
        uint32_t zero = 0;
        clEnqueueWriteBuffer(queue, bufCount, 0, 0, 4, &zero, 0, nullptr, nullptr);
        size_t localSz = 256;
        clEnqueueNDRangeKernel(queue, kernel, 1, nullptr, &batchSize, &localSz, 0, nullptr, nullptr);
        uint32_t found = 0;
        clEnqueueReadBuffer(queue, bufCount, 1, 0, 4, &found, 0, nullptr, nullptr);
        if (found > 0) {
            uint32_t nonces[64];
            uint32_t nRead = found < 64u ? found : 64u;
            clEnqueueReadBuffer(queue, bufNonces, 1, 0, nRead * 4u, nonces, 0, nullptr, nullptr);
            uint8_t hBE[32];
            for (uint32_t i = 0; i < nRead; i++) {
                if (t.verificarCompleto(nonces[i], hBE)) return (int64_t)nonces[i];
            }
        }
        return -1;
    }

    void close() {
        clReleaseMemObject(bufNonces);
        clReleaseMemObject(bufCount);
        clReleaseKernel(kernel);
        clReleaseProgram(prog);
        clReleaseCommandQueue(queue);
        clReleaseContext(ctx);
    }
};

// ==================== HILOS WIN32 Y BENCHMARK / MINADO ====================

struct CtxBenchCpu {
    const Trabajo* t;
    uint64_t base;
    bool usarAvx2;
    volatile int32_t* stop;
    volatile uint64_t* totalHashes;
};

static DWORD workerBenchCpu(void* arg) {
    CtxBenchCpu* ctx = (CtxBenchCpu*)arg;
    uint64_t cur = ctx->base;
    while (!__atomic_load_n(ctx->stop, __ATOMIC_RELAXED)) {
        if (ctx->usarAvx2) buscarCpuAvx2(*ctx->t, cur, 524288ULL, ctx->stop);
        else buscarCpuEscalar(*ctx->t, cur, 262144ULL, ctx->stop);
        __atomic_fetch_add(ctx->totalHashes, ctx->usarAvx2 ? 524288ULL : 262144ULL, __ATOMIC_RELAXED);
        cur += ctx->usarAvx2 ? 524288ULL : 262144ULL;
    }
    return 0;
}

struct CtxBenchGpu {
    MotorGpu* gpu;
    const Trabajo* t;
    size_t batch;
    volatile int32_t* stop;
    volatile uint64_t* totalHashes;
};

static DWORD workerBenchGpu(void* arg) {
    CtxBenchGpu* ctx = (CtxBenchGpu*)arg;
    uint32_t cur = 1500000000u;
    while (!__atomic_load_n(ctx->stop, __ATOMIC_RELAXED)) {
        ctx->gpu->ejecutarLote(*ctx->t, cur, ctx->batch);
        __atomic_fetch_add(ctx->totalHashes, (uint64_t)ctx->batch, __ATOMIC_RELAXED);
        cur += (uint32_t)ctx->batch;
    }
    return 0;
}

static double medirCpu(const Trabajo& t, int nThreads, bool usarAvx2, DWORD ms) {
    volatile int32_t stop = 0;
    volatile uint64_t hashes = 0;
    HANDLE hs[64];
    CtxBenchCpu ctxs[64];
    double t0 = tiempoSegundos();
    for (int i = 0; i < nThreads; i++) {
        ctxs[i] = { &t, (uint64_t)i * 200000000ULL, usarAvx2, &stop, &hashes };
        hs[i] = CreateThread(nullptr, 0, workerBenchCpu, &ctxs[i], 0, nullptr);
    }
    Sleep(ms);
    __atomic_store_n(&stop, 1, __ATOMIC_RELAXED);
    WaitForMultipleObjects((DWORD)nThreads, hs, 1, 0xFFFFFFFFu);
    for (int i = 0; i < nThreads; i++) CloseHandle(hs[i]);
    double seg = tiempoSegundos() - t0;
    return ((double)hashes / seg) / 1e6;
}

static double medirGpu(MotorGpu& gpu, const Trabajo& t, size_t batch, DWORD ms) {
    gpu.preparar(t);
    double t0 = tiempoSegundos();
    double endT = t0 + (double)ms / 1000.0;
    uint64_t total = 0;
    uint32_t cur = 10000000u;
    while (tiempoSegundos() < endT) {
        gpu.ejecutarLote(t, cur, batch);
        total += (uint64_t)batch;
        cur += (uint32_t)batch;
    }
    double seg = tiempoSegundos() - t0;
    return ((double)total / seg) / 1e6;
}

static void medirHibrido(MotorGpu& gpu, const Trabajo& t, int cpuThreads, bool usarAvx2, size_t gpuBatch, DWORD ms,
                         double& outCpu, double& outGpu) {
    volatile int32_t stop = 0;
    volatile uint64_t cpuH = 0, gpuH = 0;
    gpu.preparar(t);

    HANDLE hs[64];
    CtxBenchCpu ctxs[64];
    double t0 = tiempoSegundos();
    for (int i = 0; i < cpuThreads; i++) {
        ctxs[i] = { &t, (uint64_t)i * 150000000ULL, usarAvx2, &stop, &cpuH };
        hs[i] = CreateThread(nullptr, 0, workerBenchCpu, &ctxs[i], 0, nullptr);
    }
    CtxBenchGpu gctx = { &gpu, &t, gpuBatch, &stop, &gpuH };
    HANDLE hg = CreateThread(nullptr, 0, workerBenchGpu, &gctx, 0, nullptr);
    SetThreadPriority(hg, 2); // THREAD_PRIORITY_HIGHEST

    Sleep(ms);
    __atomic_store_n(&stop, 1, __ATOMIC_RELAXED);
    WaitForMultipleObjects((DWORD)cpuThreads, hs, 1, 0xFFFFFFFFu);
    WaitForSingleObject(hg, 0xFFFFFFFFu);
    for (int i = 0; i < cpuThreads; i++) CloseHandle(hs[i]);
    CloseHandle(hg);

    double seg = tiempoSegundos() - t0;
    outCpu = ((double)cpuH / seg) / 1e6;
    outGpu = ((double)gpuH / seg) / 1e6;
}

struct EstadoMinado {
    const Trabajo* t;
    MotorGpu* gpu;
    bool usarAvx2;
    volatile uint64_t nextNonce;
    volatile int32_t encontrado;
    volatile int64_t nonceGanador;
    volatile int32_t quienId; // 0 = iGPU, >0 = CPU hilo #
    volatile uint64_t hashesCpu;
    volatile uint64_t hashesGpu;
};

struct ArgWorkerCpu {
    EstadoMinado* st;
    int id;
};

static DWORD workerMineCpu(void* arg) {
    ArgWorkerCpu* a = (ArgWorkerCpu*)arg;
    EstadoMinado* st = a->st;
    const uint64_t batch = 1048576ULL; // 1M nonces por lote en C++ AVX2
    while (!__atomic_load_n(&st->encontrado, __ATOMIC_RELAXED)) {
        uint64_t start = __atomic_fetch_add(&st->nextNonce, batch, __ATOMIC_RELAXED);
        if (start > 0xFFFFFFFFULL) break;
        uint64_t len = (0xFFFFFFFFULL - start + 1ULL) < batch ? (0xFFFFFFFFULL - start + 1ULL) : batch;
        int64_t hit = st->usarAvx2
                ? buscarCpuAvx2(*st->t, start, len, &st->encontrado)
                : buscarCpuEscalar(*st->t, start, len, &st->encontrado);
        __atomic_fetch_add(&st->hashesCpu, len, __ATOMIC_RELAXED);
        if (hit >= 0) {
            int32_t expected = 0;
            if (__atomic_compare_exchange_n(&st->encontrado, &expected, 1, false, __ATOMIC_SEQ_CST, __ATOMIC_RELAXED)) {
                st->nonceGanador = hit;
                st->quienId = a->id;
            }
            break;
        }
    }
    return 0;
}

static DWORD workerMineGpu(void* arg) {
    EstadoMinado* st = (EstadoMinado*)arg;
    const uint64_t batch = 4194304ULL; // 4M nonces por lote iGPU
    while (!__atomic_load_n(&st->encontrado, __ATOMIC_RELAXED)) {
        uint64_t start = __atomic_fetch_add(&st->nextNonce, batch, __ATOMIC_RELAXED);
        if (start > 0xFFFFFFFFULL) break;
        uint64_t len = (0xFFFFFFFFULL - start + 1ULL) < batch ? (0xFFFFFFFFULL - start + 1ULL) : batch;
        size_t aligned = (size_t)(((len + 255ULL) / 256ULL) * 256ULL);
        int64_t hit = st->gpu->ejecutarLote(*st->t, (uint32_t)start, aligned);
        __atomic_fetch_add(&st->hashesGpu, len, __ATOMIC_RELAXED);
        if (hit >= 0) {
            int32_t expected = 0;
            if (__atomic_compare_exchange_n(&st->encontrado, &expected, 1, false, __ATOMIC_SEQ_CST, __ATOMIC_RELAXED)) {
                st->nonceGanador = hit;
                st->quienId = 0;
            }
            break;
        }
    }
    return 0;
}

static void minarDesdeCero(MotorGpu& gpu, const BloqueReal& b, int cpuThreads, bool usarAvx2) {
    Trabajo t;
    t.init(&b);
    gpu.preparar(t);

    char targetHex[65];
    bytesToHex32(t.targetBE, targetHex);

    printf("==========================================================================\n");
    printf("C++ CLANG -O3 -mavx2: MINADO REAL DESDE NONCE = 0 (CPU + iGPU)\n");
    printf("==========================================================================\n");
    printf("Bloque objetivo : %s\n", b.nombre);
    printf("Prev Block      : %s\n", b.prevHex);
    printf("Merkle Root     : %s\n", b.merkleHex);
    printf("Timestamp (UTC) : %u (0x%08x)\n", b.timestamp, b.timestamp);
    printf("Bits (Target)   : 0x%08x\n", b.bits);
    printf("Target          : %s\n", targetHex);
    printf("Motores activos : %d hilos CPU (%s) + %s (%u CUs OpenCL 3.0)\n",
           cpuThreads, usarAvx2 ? "AVX2 8-Lane SIMD" : "Escalar Midstate", gpu.deviceName, gpu.computeUnits);
    printf("Iniciando busqueda exhaustiva desde nonce = 0...\n\n");
    fflush(nullptr);

    EstadoMinado st;
    st.t = &t; st.gpu = &gpu; st.usarAvx2 = usarAvx2;
    st.nextNonce = 0; st.encontrado = 0; st.nonceGanador = -1; st.quienId = -1;
    st.hashesCpu = 0; st.hashesGpu = 0;

    HANDLE hs[64];
    ArgWorkerCpu args[64];
    double t0 = tiempoSegundos();
    for (int i = 0; i < cpuThreads; i++) {
        args[i] = { &st, i + 1 };
        hs[i] = CreateThread(nullptr, 0, workerMineCpu, &args[i], 0, nullptr);
    }
    HANDLE hg = CreateThread(nullptr, 0, workerMineGpu, &st, 0, nullptr);
    SetThreadPriority(hg, 2);

    while (!__atomic_load_n(&st.encontrado, __ATOMIC_RELAXED)) {
        Sleep(2000);
        if (__atomic_load_n(&st.encontrado, __ATOMIC_RELAXED)) break;
        double seg = tiempoSegundos() - t0;
        uint64_t hC = __atomic_load_n(&st.hashesCpu, __ATOMIC_RELAXED);
        uint64_t hG = __atomic_load_n(&st.hashesGpu, __ATOMIC_RELAXED);
        uint64_t hT = hC + hG;
        double pct = 100.0 * (double)(hT < b.nonceReal ? hT : b.nonceReal) / (double)b.nonceReal;
        printf("  [%5.1fs] Progreso: %5.1f%% | Nonces: %13llu | Total: %6.2f MH/s (CPU: %5.2f + iGPU: %5.2f)\n",
               seg, pct, (unsigned long long)hT, (double)hT / seg / 1e6, (double)hC / seg / 1e6, (double)hG / seg / 1e6);
        fflush(nullptr);
    }

    WaitForMultipleObjects((DWORD)cpuThreads, hs, 1, 0xFFFFFFFFu);
    WaitForSingleObject(hg, 0xFFFFFFFFu);
    double totalSeg = tiempoSegundos() - t0;
    for (int i = 0; i < cpuThreads; i++) CloseHandle(hs[i]);
    CloseHandle(hg);

    uint64_t hC = st.hashesCpu, hG = st.hashesGpu, hT = hC + hG;
    printf("\n==========================================================================\n");
    if (st.nonceGanador >= 0) {
        uint8_t hBE[32];
        bool powOk = t.verificarCompleto((uint32_t)st.nonceGanador, hBE);
        char hHex[65];
        bytesToHex32(hBE, hHex);
        printf("BLOQUE EXTRAIDO REALMENTE DESDE NONCE = 0 (C++ CLANG)!\n");
        if (st.quienId == 0) printf("Encontrado por     : iGPU OpenCL (%s)\n", gpu.deviceName);
        else printf("Encontrado por     : CPU %s (Hilo #%d)\n", usarAvx2 ? "AVX2 8-Lane" : "Escalar", st.quienId);
        printf("Nonce encontrado   : %llu (0x%08x)\n", (unsigned long long)st.nonceGanador, (uint32_t)st.nonceGanador);
        printf("Nonce historico    : %u (0x%08x) -> %s\n", b.nonceReal, b.nonceReal,
               (uint32_t)st.nonceGanador == b.nonceReal ? "COINCIDE EXACTAMENTE" : "OTRO NONCE VALIDO");
        printf("Hash calculado     : %s\n", hHex);
        printf("Hash historico     : %s\n", b.hashEsperado);
        printf("Hash coincide      : %s\n", strcmp(hHex, b.hashEsperado) == 0 ? "true" : "false");
        printf("PoW (Hash < Target): %s\n", powOk ? "true" : "false");
        printf("Tiempo total       : %.2f segundos (%.2f minutos)\n", totalSeg, totalSeg / 60.0);
        printf("Hashes procesados  : %llu (CPU: %llu [%.1f%%] | iGPU: %llu [%.1f%%])\n",
               (unsigned long long)hT, (unsigned long long)hC, 100.0 * hC / (double)hT,
               (unsigned long long)hG, 100.0 * hG / (double)hT);
        printf("Potencia sostenida : %.2f MH/s TOTAL  (CPU: %.2f MH/s + iGPU: %.2f MH/s)\n",
               (double)hT / totalSeg / 1e6, (double)hC / totalSeg / 1e6, (double)hG / totalSeg / 1e6);
    } else {
        printf("No se encontro nonce valido.\n");
    }
    printf("==========================================================================\n");
    fflush(nullptr);
}

static bool selfTest(MotorGpu& gpu) {
    printf("=== SELF-TEST BIT-EXACTO C++ (ESCALAR + AVX2 8-LANE + iGPU OPENCL) ===\n");
    for (int i = 0; i < 4; i++) {
        Trabajo t;
        t.init(&BLOQUES[i]);
        uint64_t r = BLOQUES[i].nonceReal;
        int64_t fEsc = buscarCpuEscalar(t, r > 10000 ? r - 10000 : 0, 20000, nullptr);
        int64_t fAvx = buscarCpuAvx2(t, r > 12345 ? r - 12345 : 0, 32768, nullptr);
        gpu.preparar(t);
        int64_t fGpu = gpu.ejecutarLote(t, (uint32_t)(r > 54321 ? r - 54321 : 0), 131072);
        bool ok = (fEsc == (int64_t)r) && (fAvx == (int64_t)r) && (fGpu == (int64_t)r);
        printf("  %-34s | Escalar: %s | AVX2: %s | iGPU: %s\n",
               BLOQUES[i].nombre, fEsc == (int64_t)r ? "OK" : "FALLO",
               fAvx == (int64_t)r ? "OK" : "FALLO", fGpu == (int64_t)r ? "OK" : "FALLO");
        if (!ok) return false;
    }
    printf("SELF-TEST C++ 100%% SUPERADO.\n\n");
    fflush(nullptr);
    return true;
}

static int parseArgs(const char* cmd, char* argv[], int maxArgs, char* buf, int bufSz) {
    int argc = 0, bi = 0;
    const char* p = cmd;
    while (*p && argc < maxArgs) {
        while (*p == ' ' || *p == '\t') p++;
        if (!*p) break;
        bool q = (*p == '"');
        if (q) p++;
        argv[argc++] = &buf[bi];
        while (*p && (q ? *p != '"' : (*p != ' ' && *p != '\t'))) {
            if (bi < bufSz - 1) buf[bi++] = *p;
            p++;
        }
        if (q && *p == '"') p++;
        buf[bi++] = '\0';
    }
    return argc;
}

extern "C" void mainCRTStartup() {
    char argBuf[1024];
    char* argv[16];
    int argc = parseArgs(GetCommandLineA(), argv, 16, argBuf, sizeof(argBuf));

    SYSTEM_INFO si;
    GetSystemInfo(&si);
    int nCpu = (int)si.dwNumberOfProcessors;

    MotorGpu gpu;
    if (!gpu.init()) {
        printf("Error inicializando OpenCL iGPU.\n");
        ExitProcess(1);
    }

    printf("C++ Clang 23 (-O3 -mavx2) | CPU: %d hilos logicos | iGPU: %s (%u CUs @ %u MHz)\n\n",
           nCpu, gpu.deviceName, gpu.computeUnits, gpu.maxClockMHz);
    fflush(nullptr);

    const char* modo = argc > 1 ? argv[1] : "--bench";
    int threads = argc > 2 ? atoi(argv[2]) : nCpu;
    bool usarAvx2 = (argc <= 3) || (strcmp(argv[3], "escalar") != 0);

    if (strcmp(modo, "--bench") == 0) {
        if (!selfTest(gpu)) { gpu.close(); ExitProcess(1); }
        Trabajo t;
        t.init(&BLOQUES[0]);
        printf("=== BENCHMARK C++ CLANG (3s por motor, plan de energia actual 75%%) ===\n");
        double mEsc = medirCpu(t, nCpu, false, 3000);
        printf("  1) CPU Escalar Midstate (%d hilos):      %6.2f MH/s\n", nCpu, mEsc);
        double mAvx = medirCpu(t, nCpu, true, 3000);
        printf("  2) CPU AVX2 8-Lane SIMD (%d hilos):      %6.2f MH/s\n", nCpu, mAvx);
        double mGpu = medirGpu(gpu, t, 4194304, 3000);
        printf("  3) iGPU OpenCL 3.0 (%s): %6.2f MH/s\n", gpu.deviceName, mGpu);

        bool bestAvx = mAvx >= mEsc;
        double hc1, hg1, hc2, hg2;
        medirHibrido(gpu, t, nCpu - 1, bestAvx, 4194304, 3500, hc1, hg1);
        printf("  4) Hibrido (%dT %s + iGPU):             %6.2f MH/s (CPU: %.2f + iGPU: %.2f)\n",
               nCpu - 1, bestAvx ? "AVX2" : "Escalar", hc1 + hg1, hc1, hg1);
        medirHibrido(gpu, t, nCpu, bestAvx, 4194304, 3500, hc2, hg2);
        printf("  5) Hibrido (%dT %s + iGPU):             %6.2f MH/s (CPU: %.2f + iGPU: %.2f)\n",
               nCpu, bestAvx ? "AVX2" : "Escalar", hc2 + hg2, hc2, hg2);
        fflush(nullptr);
    } else if (strcmp(modo, "--mine-genesis") == 0) {
        minarDesdeCero(gpu, BLOQUES[0], threads, usarAvx2);
    } else if (strcmp(modo, "--mine-100000") == 0) {
        minarDesdeCero(gpu, BLOQUES[1], threads, usarAvx2);
    } else if (strcmp(modo, "--mine-righto") == 0) {
        minarDesdeCero(gpu, BLOQUES[2], threads, usarAvx2);
    } else if (strcmp(modo, "--mine-actual") == 0) {
        minarDesdeCero(gpu, BLOQUES[3], threads, usarAvx2);
    }

    gpu.close();
    ExitProcess(0);
}
