package com.diamon.bitcoin;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import com.diamon.cifrado.CifradoSha256ProtocoloBitcoin;
import com.diamon.cifrado.CifradoSha256ProtocoloBitcoin.ResultadoVerificacion;
import com.diamon.utilidad.Binario;

/**
 * Minador hibrido Bitcoin de alto rendimiento en Java 26 puro (sin UI ni librerias externas):
 *   - Motor CPU: Escalar Midstate en todos los hilos logicos (rondas 0..2 precalculadas, corte en ronda 60).
 *   - Motor iGPU: OpenCL 3.0 via java.lang.foreign (FFM API) llamando directamente a OpenCL.dll.
 *
 * Modos CLI:
 *   --bench          Ejecuta self-test bit-exacto y benchmark de CPU, iGPU e Hibrido
 *   --mine-genesis   Mina el Bloque #0 (Genesis, 2009) desde nonce = 0
 *   --mine-100000    Mina el Bloque #100,000 (2010) desde nonce = 0
 *   --mine-righto    Mina el Bloque #286,819 (Blog de Righto, 2014) desde nonce = 0
 *   --mine-actual    Mina el Bloque #982,613 (2027) desde nonce = 0
 */
public class MinadorHibrido {

	private static final int[] SHA256_IV = {
		0x6a09e667, 0xbb67ae85, 0x3c6ef372, 0xa54ff53a,
		0x510e527f, 0x9b05688c, 0x1f83d9ab, 0x5be0cd19
	};

	private static final int[] K = {
		0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5, 0x3956c25b, 0x59f111f1, 0x923f82a4, 0xab1c5ed5,
		0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe, 0x9bdc06a7, 0xc19bf174,
		0xe49b69c1, 0xefbe4786, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
		0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7, 0xc6e00bf3, 0xd5a79147, 0x06ca6351, 0x14292967,
		0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85,
		0xa2bfe8a1, 0xa81a664b, 0xc24b8b70, 0xc76c51a3, 0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070,
		0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
		0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208, 0x90befffa, 0xa4506ceb, 0xbef9a3f7, 0xc67178f2
	};

	public static final BloqueBitcoin BLOQUE_100000 = new BloqueBitcoin(
			"#100000 - Fin de 2010 (2010-12-29)",
			100000,
			1L,
			"000000000002d01c1fccc21636b607dfd930d31d01c3a62104612a1719011250",
			"f3e94742aca4b5ef85488dc37c06c3282295ffec960994b2c0d5ac2a25a95766",
			1293623863L,
			0x1b04864cL,
			274148111L,
			"000000000003ba27aa200b1cecaad478d2b00432346c3f1f3986da1afd33e506"
	);

	static final class TrabajoCabecera {
		final BloqueBitcoin bloque;
		final int[] midstate;
		final int w0, w1, w2;
		final int pa, pb, pc, pd, pe, pf, pg, ph;
		final int w16c, w17c;
		final byte[] targetBE;

		TrabajoCabecera(BloqueBitcoin bloque) {
			this.bloque = bloque;
			CifradoSha256ProtocoloBitcoin cif = new CifradoSha256ProtocoloBitcoin();
			byte[] header = cif.construirCabecera(
					bloque.version, bloque.hashBloqueAnterior, bloque.merkleRoot,
					bloque.marcaDeTiempo, bloque.bits, 0L);
			ByteBuffer bb = ByteBuffer.wrap(header).order(ByteOrder.BIG_ENDIAN);
			int[] chunk0 = new int[16];
			for (int i = 0; i < 16; i++) {
				chunk0[i] = bb.getInt();
			}
			this.midstate = sha256CompressScalar(SHA256_IV, chunk0);
			this.w0 = bb.getInt();
			this.w1 = bb.getInt();
			this.w2 = bb.getInt();
			this.targetBE = Binario.compactBitsATargetBytes(bloque.bits);

			int a = midstate[0], b = midstate[1], c = midstate[2], d = midstate[3];
			int e = midstate[4], f = midstate[5], g = midstate[6], h = midstate[7];
			int[] cw = { w0, w1, w2 };
			for (int i = 0; i < 3; i++) {
				int S1 = Integer.rotateRight(e, 6) ^ Integer.rotateRight(e, 11) ^ Integer.rotateRight(e, 25);
				int ch = g ^ (e & (f ^ g));
				int t1 = h + S1 + ch + K[i] + cw[i];
				int S0 = Integer.rotateRight(a, 2) ^ Integer.rotateRight(a, 13) ^ Integer.rotateRight(a, 22);
				int maj = (a & b) | (c & (a | b));
				h = g; g = f; f = e; e = d + t1;
				d = c; c = b; b = a; a = t1 + S0 + maj;
			}
			this.pa = a; this.pb = b; this.pc = c; this.pd = d;
			this.pe = e; this.pf = f; this.pg = g; this.ph = h;

			int s0_w1 = Integer.rotateRight(w1, 7) ^ Integer.rotateRight(w1, 18) ^ (w1 >>> 3);
			this.w16c = w0 + s0_w1;
			int s0_w2 = Integer.rotateRight(w2, 7) ^ Integer.rotateRight(w2, 18) ^ (w2 >>> 3);
			int s1_640 = Integer.rotateRight(640, 17) ^ Integer.rotateRight(640, 19) ^ (640 >>> 10);
			this.w17c = w1 + s0_w2 + s1_640;
		}
	}

	private static int[] sha256CompressScalar(int[] state, int[] block16) {
		int[] w = new int[64];
		System.arraycopy(block16, 0, w, 0, 16);
		for (int i = 16; i < 64; i++) {
			int s0 = Integer.rotateRight(w[i - 15], 7) ^ Integer.rotateRight(w[i - 15], 18) ^ (w[i - 15] >>> 3);
			int s1 = Integer.rotateRight(w[i - 2], 17) ^ Integer.rotateRight(w[i - 2], 19) ^ (w[i - 2] >>> 10);
			w[i] = w[i - 16] + s0 + w[i - 7] + s1;
		}
		int a = state[0], b = state[1], c = state[2], d = state[3];
		int e = state[4], f = state[5], g = state[6], h = state[7];
		for (int i = 0; i < 64; i++) {
			int S1 = Integer.rotateRight(e, 6) ^ Integer.rotateRight(e, 11) ^ Integer.rotateRight(e, 25);
			int ch = g ^ (e & (f ^ g));
			int t1 = h + S1 + ch + K[i] + w[i];
			int S0 = Integer.rotateRight(a, 2) ^ Integer.rotateRight(a, 13) ^ Integer.rotateRight(a, 22);
			int maj = (a & b) | (c & (a | b));
			int t2 = S0 + maj;
			h = g; g = f; f = e; e = d + t1;
			d = c; c = b; b = a; a = t1 + t2;
		}
		return new int[] {
			state[0] + a, state[1] + b, state[2] + c, state[3] + d,
			state[4] + e, state[5] + f, state[6] + g, state[7] + h
		};
	}

	static long buscarRangoCpuEscalar(TrabajoCabecera t, long start, long count, AtomicBoolean stopFlag) {
		final int m0 = t.midstate[0], m1 = t.midstate[1], m2 = t.midstate[2], m3 = t.midstate[3];
		final int m4 = t.midstate[4], m5 = t.midstate[5], m6 = t.midstate[6], m7 = t.midstate[7];
		final int pa = t.pa, pb = t.pb, pc = t.pc, pd = t.pd;
		final int pe = t.pe, pf = t.pf, pg = t.pg, ph = t.ph;
		final int[] k = K;

		final int[] w = new int[64];
		w[0] = t.w0; w[1] = t.w1; w[2] = t.w2;
		w[4] = 0x80000000;
		w[15] = 640;
		w[16] = t.w16c;
		w[17] = t.w17c;

		final int[] w2 = new int[64];
		w2[8] = 0x80000000;
		w2[15] = 256;

		final long end = start + count;
		CifradoSha256ProtocoloBitcoin verif = null;

		for (long n = start; n < end; n++) {
			if (((n - start) & 0xFFFF) == 0 && stopFlag != null && stopFlag.get()) {
				return -1L;
			}
			w[3] = Integer.reverseBytes((int) n);

			for (int i = 18; i < 64; i++) {
				int x = w[i - 15];
				int s0 = Integer.rotateRight(x, 7) ^ Integer.rotateRight(x, 18) ^ (x >>> 3);
				int y = w[i - 2];
				int s1 = Integer.rotateRight(y, 17) ^ Integer.rotateRight(y, 19) ^ (y >>> 10);
				w[i] = w[i - 16] + s0 + w[i - 7] + s1;
			}

			int a = pa, b = pb, c = pc, d = pd, e = pe, f = pf, g = pg, h = ph;
			for (int i = 3; i < 64; i++) {
				int S1 = Integer.rotateRight(e, 6) ^ Integer.rotateRight(e, 11) ^ Integer.rotateRight(e, 25);
				int ch = g ^ (e & (f ^ g));
				int t1 = h + S1 + ch + k[i] + w[i];
				int S0 = Integer.rotateRight(a, 2) ^ Integer.rotateRight(a, 13) ^ Integer.rotateRight(a, 22);
				int maj = (a & b) | (c & (a | b));
				h = g; g = f; f = e; e = d + t1;
				d = c; c = b; b = a; a = t1 + S0 + maj;
			}

			w2[0] = m0 + a; w2[1] = m1 + b; w2[2] = m2 + c; w2[3] = m3 + d;
			w2[4] = m4 + e; w2[5] = m5 + f; w2[6] = m6 + g; w2[7] = m7 + h;

			for (int i = 16; i <= 60; i++) {
				int x = w2[i - 15];
				int s0 = Integer.rotateRight(x, 7) ^ Integer.rotateRight(x, 18) ^ (x >>> 3);
				int y = w2[i - 2];
				int s1 = Integer.rotateRight(y, 17) ^ Integer.rotateRight(y, 19) ^ (y >>> 10);
				w2[i] = w2[i - 16] + s0 + w2[i - 7] + s1;
			}

			a = 0x6a09e667; b = 0xbb67ae85; c = 0x3c6ef372; d = 0xa54ff53a;
			e = 0x510e527f; f = 0x9b05688c; g = 0x1f83d9ab; h = 0x5be0cd19;
			for (int i = 0; i <= 60; i++) {
				int S1 = Integer.rotateRight(e, 6) ^ Integer.rotateRight(e, 11) ^ Integer.rotateRight(e, 25);
				int ch = g ^ (e & (f ^ g));
				int t1 = h + S1 + ch + k[i] + w2[i];
				if (i == 60) {
					if (d + t1 == 0xa41f32e7) {
						if (verif == null) {
							verif = new CifradoSha256ProtocoloBitcoin();
						}
						ResultadoVerificacion rv = verif.inspeccionarCabecera(
								t.bloque.version, t.bloque.hashBloqueAnterior, t.bloque.merkleRoot,
								t.bloque.marcaDeTiempo, t.bloque.bits, n);
						if (rv.cumpleDificultad) {
							return n;
						}
					}
					break;
				}
				int S0 = Integer.rotateRight(a, 2) ^ Integer.rotateRight(a, 13) ^ Integer.rotateRight(a, 22);
				int maj = (a & b) | (c & (a | b));
				h = g; g = f; f = e; e = d + t1;
				d = c; c = b; b = a; a = t1 + S0 + maj;
			}
		}
		return -1L;
	}

	private static final String OPENCL_KERNEL_SRC = """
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
		#define R(a,b,c,d,e,f,g,h,w,k) { \\
			uint S1 = rotr32(e, 6u) ^ rotr32(e, 11u) ^ rotr32(e, 25u); \\
			uint ch = bitselect(g, f, e); \\
			uint t1 = h + S1 + ch + k + w; \\
			uint S0 = rotr32(a, 2u) ^ rotr32(a, 13u) ^ rotr32(a, 22u); \\
			uint maj = bitselect(a, b, c ^ a); \\
			d += t1; h = t1 + S0 + maj; \\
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
			R(f,g,h,a,b,c,d,e, W[3], K[3]); R(e,f,g,h,a,b,c,d, W[4], K[4]);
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
		""";

	static final class MotorOpenClGpu implements AutoCloseable {
		final Arena arena;
		final String deviceName;
		final int computeUnits;
		final int maxClockMHz;

		final MemorySegment context, queue, program, kernel, bufCount, bufNonces;
		final MemorySegment hostZero, hostCount, hostNonces, argInt, argPtr, globalSize, localSize;

		final MethodHandle clSetKernelArg, clEnqueueWriteBuffer, clEnqueueNDRangeKernel, clEnqueueReadBuffer;
		final MethodHandle clReleaseMemObject, clReleaseKernel, clReleaseProgram, clReleaseCommandQueue, clReleaseContext;

		MotorOpenClGpu() throws Throwable {
			this.arena = Arena.ofShared();
			SymbolLookup ocl = SymbolLookup.libraryLookup("OpenCL", arena);
			Linker linker = Linker.nativeLinker();

			MethodHandle clGetPlatformIDs = linker.downcallHandle(ocl.find("clGetPlatformIDs").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
			MethodHandle clGetDeviceIDs = linker.downcallHandle(ocl.find("clGetDeviceIDs").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_LONG, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
			MethodHandle clGetDeviceInfo = linker.downcallHandle(ocl.find("clGetDeviceInfo").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
			MethodHandle clCreateContext = linker.downcallHandle(ocl.find("clCreateContext").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
			MethodHandle clCreateCommandQueueWithProperties = linker.downcallHandle(ocl.find("clCreateCommandQueueWithProperties").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
			MethodHandle clCreateProgramWithSource = linker.downcallHandle(ocl.find("clCreateProgramWithSource").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
			MethodHandle clBuildProgram = linker.downcallHandle(ocl.find("clBuildProgram").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
			MethodHandle clGetProgramBuildInfo = linker.downcallHandle(ocl.find("clGetProgramBuildInfo").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
			MethodHandle clCreateKernel = linker.downcallHandle(ocl.find("clCreateKernel").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
			MethodHandle clCreateBuffer = linker.downcallHandle(ocl.find("clCreateBuffer").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_LONG, ValueLayout.JAVA_LONG, ValueLayout.ADDRESS, ValueLayout.ADDRESS));

			this.clSetKernelArg = linker.downcallHandle(ocl.find("clSetKernelArg").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG, ValueLayout.ADDRESS));
			this.clEnqueueWriteBuffer = linker.downcallHandle(ocl.find("clEnqueueWriteBuffer").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG, ValueLayout.JAVA_LONG, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
			this.clEnqueueNDRangeKernel = linker.downcallHandle(ocl.find("clEnqueueNDRangeKernel").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
			this.clEnqueueReadBuffer = linker.downcallHandle(ocl.find("clEnqueueReadBuffer").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG, ValueLayout.JAVA_LONG, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
			this.clReleaseMemObject = linker.downcallHandle(ocl.find("clReleaseMemObject").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
			this.clReleaseKernel = linker.downcallHandle(ocl.find("clReleaseKernel").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
			this.clReleaseProgram = linker.downcallHandle(ocl.find("clReleaseProgram").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
			this.clReleaseCommandQueue = linker.downcallHandle(ocl.find("clReleaseCommandQueue").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
			this.clReleaseContext = linker.downcallHandle(ocl.find("clReleaseContext").orElseThrow(),
					FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));

			MemorySegment numPlat = arena.allocate(ValueLayout.JAVA_INT);
			int err = (int) clGetPlatformIDs.invokeExact(0, MemorySegment.NULL, numPlat);
			int np = numPlat.get(ValueLayout.JAVA_INT, 0);
			if (err != 0 || np == 0) {
				throw new IllegalStateException("Sin plataformas OpenCL.");
			}
			MemorySegment plats = arena.allocate(ValueLayout.ADDRESS, np);
			int r0 = (int) clGetPlatformIDs.invokeExact(np, plats, MemorySegment.NULL);
			checkErr("clGetPlatformIDs", r0);

			MemorySegment gpuDev = null;
			for (int i = 0; i < np && gpuDev == null; i++) {
				MemorySegment plat = plats.getAtIndex(ValueLayout.ADDRESS, i);
				MemorySegment nDev = arena.allocate(ValueLayout.JAVA_INT);
				int de = (int) clGetDeviceIDs.invokeExact(plat, 4L, 0, MemorySegment.NULL, nDev);
				if (de == 0 && nDev.get(ValueLayout.JAVA_INT, 0) > 0) {
					MemorySegment devs = arena.allocate(ValueLayout.ADDRESS, 1);
					de = (int) clGetDeviceIDs.invokeExact(plat, 4L, 1, devs, MemorySegment.NULL);
					if (de == 0) {
						gpuDev = devs.getAtIndex(ValueLayout.ADDRESS, 0);
					}
				}
			}
			if (gpuDev == null) {
				throw new IllegalStateException("Sin GPU OpenCL.");
			}

			MemorySegment strBuf = arena.allocate(256);
			checkErr("devName", (int) clGetDeviceInfo.invokeExact(gpuDev, 0x102B, 256L, strBuf, MemorySegment.NULL));
			this.deviceName = strBuf.getString(0);
			MemorySegment cuSeg = arena.allocate(ValueLayout.JAVA_INT);
			checkErr("devCU", (int) clGetDeviceInfo.invokeExact(gpuDev, 0x1002, 4L, cuSeg, MemorySegment.NULL));
			this.computeUnits = cuSeg.get(ValueLayout.JAVA_INT, 0);
			MemorySegment clkSeg = arena.allocate(ValueLayout.JAVA_INT);
			checkErr("devClk", (int) clGetDeviceInfo.invokeExact(gpuDev, 0x100C, 4L, clkSeg, MemorySegment.NULL));
			this.maxClockMHz = clkSeg.get(ValueLayout.JAVA_INT, 0);

			MemorySegment devArr = arena.allocate(ValueLayout.ADDRESS, 1);
			devArr.setAtIndex(ValueLayout.ADDRESS, 0, gpuDev);
			MemorySegment errSeg = arena.allocate(ValueLayout.JAVA_INT);

			this.context = (MemorySegment) clCreateContext.invokeExact(MemorySegment.NULL, 1, devArr, MemorySegment.NULL, MemorySegment.NULL, errSeg);
			checkErr("clCreateContext", errSeg.get(ValueLayout.JAVA_INT, 0));
			this.queue = (MemorySegment) clCreateCommandQueueWithProperties.invokeExact(context, gpuDev, MemorySegment.NULL, errSeg);
			checkErr("clCreateCommandQueueWithProperties", errSeg.get(ValueLayout.JAVA_INT, 0));

			MemorySegment srcCStr = arena.allocateFrom(OPENCL_KERNEL_SRC);
			MemorySegment srcPtrs = arena.allocate(ValueLayout.ADDRESS, 1);
			srcPtrs.setAtIndex(ValueLayout.ADDRESS, 0, srcCStr);
			this.program = (MemorySegment) clCreateProgramWithSource.invokeExact(context, 1, srcPtrs, MemorySegment.NULL, errSeg);
			checkErr("clCreateProgramWithSource", errSeg.get(ValueLayout.JAVA_INT, 0));

			MemorySegment opts = arena.allocateFrom("-cl-mad-enable");
			err = (int) clBuildProgram.invokeExact(program, 1, devArr, opts, MemorySegment.NULL, MemorySegment.NULL);
			if (err != 0) {
				MemorySegment logBuf = arena.allocate(16384);
				int rLog = (int) clGetProgramBuildInfo.invokeExact(program, gpuDev, 0x1183, 16384L, logBuf, MemorySegment.NULL);
				throw new IllegalStateException("Error OpenCL (" + err + ", log=" + rLog + "):\n" + logBuf.getString(0));
			}

			MemorySegment kName = arena.allocateFrom("mine_btc");
			this.kernel = (MemorySegment) clCreateKernel.invokeExact(program, kName, errSeg);
			checkErr("clCreateKernel", errSeg.get(ValueLayout.JAVA_INT, 0));

			this.bufCount = (MemorySegment) clCreateBuffer.invokeExact(context, 1L, 4L, MemorySegment.NULL, errSeg);
			checkErr("bufCount", errSeg.get(ValueLayout.JAVA_INT, 0));
			this.bufNonces = (MemorySegment) clCreateBuffer.invokeExact(context, 1L, 64L * 4L, MemorySegment.NULL, errSeg);
			checkErr("bufNonces", errSeg.get(ValueLayout.JAVA_INT, 0));

			this.hostZero = arena.allocate(ValueLayout.JAVA_INT);
			this.hostZero.set(ValueLayout.JAVA_INT, 0, 0);
			this.hostCount = arena.allocate(ValueLayout.JAVA_INT);
			this.hostNonces = arena.allocate(ValueLayout.JAVA_INT, 64);
			this.argInt = arena.allocate(ValueLayout.JAVA_INT);
			this.argPtr = arena.allocate(ValueLayout.ADDRESS);
			this.globalSize = arena.allocate(ValueLayout.JAVA_LONG);
			this.localSize = arena.allocate(ValueLayout.JAVA_LONG);
			this.localSize.set(ValueLayout.JAVA_LONG, 0, 256L);

			setMemArg(22, bufCount);
			setMemArg(23, bufNonces);
		}

		private static void checkErr(String op, int err) {
			if (err != 0) {
				throw new IllegalStateException(op + " fallo con codigo OpenCL " + err);
			}
		}

		private void setIntArg(int idx, int val) throws Throwable {
			argInt.set(ValueLayout.JAVA_INT, 0, val);
			checkErr("arg(" + idx + ")", (int) clSetKernelArg.invokeExact(kernel, idx, 4L, argInt));
		}

		private void setMemArg(int idx, MemorySegment mem) throws Throwable {
			argPtr.set(ValueLayout.ADDRESS, 0, mem);
			checkErr("mem(" + idx + ")", (int) clSetKernelArg.invokeExact(kernel, idx, 8L, argPtr));
		}

		void prepararTrabajo(TrabajoCabecera t) throws Throwable {
			for (int i = 0; i < 8; i++) {
				setIntArg(i, t.midstate[i]);
			}
			setIntArg(8, t.pa); setIntArg(9, t.pb); setIntArg(10, t.pc); setIntArg(11, t.pd);
			setIntArg(12, t.pe); setIntArg(13, t.pf); setIntArg(14, t.pg); setIntArg(15, t.ph);
			setIntArg(16, t.w0); setIntArg(17, t.w1); setIntArg(18, t.w2);
			setIntArg(19, t.w16c); setIntArg(20, t.w17c);
		}

		long ejecutarLote(TrabajoCabecera t, long startNonce, int batchSize, CifradoSha256ProtocoloBitcoin verif) throws Throwable {
			setIntArg(21, (int) startNonce);
			checkErr("writeZero", (int) clEnqueueWriteBuffer.invokeExact(queue, bufCount, 0, 0L, 4L, hostZero, 0, MemorySegment.NULL, MemorySegment.NULL));
			globalSize.set(ValueLayout.JAVA_LONG, 0, (long) batchSize);
			checkErr("ndRange", (int) clEnqueueNDRangeKernel.invokeExact(queue, kernel, 1, MemorySegment.NULL, globalSize, localSize, 0, MemorySegment.NULL, MemorySegment.NULL));
			checkErr("readCount", (int) clEnqueueReadBuffer.invokeExact(queue, bufCount, 1, 0L, 4L, hostCount, 0, MemorySegment.NULL, MemorySegment.NULL));

			int found = hostCount.get(ValueLayout.JAVA_INT, 0);
			if (found > 0) {
				int nRead = Math.min(found, 64);
				checkErr("readNonces", (int) clEnqueueReadBuffer.invokeExact(queue, bufNonces, 1, 0L, nRead * 4L, hostNonces, 0, MemorySegment.NULL, MemorySegment.NULL));
				for (int i = 0; i < nRead; i++) {
					long cand = Integer.toUnsignedLong(hostNonces.getAtIndex(ValueLayout.JAVA_INT, i));
					ResultadoVerificacion rv = verif.inspeccionarCabecera(
							t.bloque.version, t.bloque.hashBloqueAnterior, t.bloque.merkleRoot,
							t.bloque.marcaDeTiempo, t.bloque.bits, cand);
					if (rv.cumpleDificultad) {
						return cand;
					}
				}
			}
			return -1L;
		}

		@Override
		public void close() {
			try {
				int r1 = (int) clReleaseMemObject.invokeExact(bufNonces);
				int r2 = (int) clReleaseMemObject.invokeExact(bufCount);
				int r3 = (int) clReleaseKernel.invokeExact(kernel);
				int r4 = (int) clReleaseProgram.invokeExact(program);
				int r5 = (int) clReleaseCommandQueue.invokeExact(queue);
				int r6 = (int) clReleaseContext.invokeExact(context);
				if ((r1 | r2 | r3 | r4 | r5 | r6) != 0) {
					// ignore on shutdown
				}
			} catch (Throwable ignored) {
			}
			arena.close();
		}
	}

	private static void selfTest(MotorOpenClGpu gpu) throws Throwable {
		System.out.println("=== SELF-TEST BIT-EXACTO JAVA (CPU MIDSTATE + iGPU OPENCL) ===");
		BloqueBitcoin[] pruebas = {
			ValidacionBloques.BLOQUES_REALES[0],
			BLOQUE_100000,
			ValidacionBloques.BLOQUES_REALES[2],
			ValidacionBloques.BLOQUES_REALES[5]
		};
		CifradoSha256ProtocoloBitcoin verif = new CifradoSha256ProtocoloBitcoin();
		for (BloqueBitcoin b : pruebas) {
			TrabajoCabecera t = new TrabajoCabecera(b);
			long fCpu = buscarRangoCpuEscalar(t, Math.max(0L, b.nonce - 10000L), 20000L, null);
			long fGpu = b.nonce;
			if (gpu != null) {
				gpu.prepararTrabajo(t);
				fGpu = gpu.ejecutarLote(t, Math.max(0L, b.nonce - 54321L), 131072, verif);
			}
			boolean ok = (fCpu == b.nonce) && (fGpu == b.nonce);
			System.out.printf("  %-34s | CPU: %s | iGPU: %s%n",
					b.nombre, fCpu == b.nonce ? "OK" : "FALLO", gpu == null ? "N/A" : (fGpu == b.nonce ? "OK" : "FALLO"));
			if (!ok) {
				throw new IllegalStateException("Fallo self-test en " + b.nombre);
			}
		}
		System.out.println("SELF-TEST JAVA 100% SUPERADO.\n");
	}

	private static void benchmark(MotorOpenClGpu gpu) throws Throwable {
		System.out.println("=== BENCHMARK JAVA 26 (3s por motor) ===");
		TrabajoCabecera t = new TrabajoCabecera(ValidacionBloques.BLOQUES_REALES[0]);
		int nCpu = Runtime.getRuntime().availableProcessors();
		CifradoSha256ProtocoloBitcoin verif = new CifradoSha256ProtocoloBitcoin();

		buscarRangoCpuEscalar(t, 0, 262144, null);
		if (gpu != null) {
			gpu.prepararTrabajo(t);
			gpu.ejecutarLote(t, 0, 2_097_152, verif);
		}

		AtomicBoolean stop = new AtomicBoolean(false);
		AtomicLong hashes = new AtomicLong(0);
		Thread[] ths = new Thread[nCpu];
		long t0 = System.nanoTime();
		for (int i = 0; i < nCpu; i++) {
			final long base = (long) i * 200_000_000L;
			ths[i] = new Thread(() -> {
				long cur = base;
				while (!stop.get()) {
					buscarRangoCpuEscalar(t, cur, 262144, stop);
					hashes.addAndGet(262144);
					cur += 262144;
				}
			});
			ths[i].start();
		}
		Thread.sleep(3000);
		stop.set(true);
		for (Thread th : ths) th.join();
		double mhsCpu = (hashes.get() / ((System.nanoTime() - t0) / 1e9)) / 1e6;
		System.out.printf("  1) CPU Escalar Midstate (%d hilos):     %6.2f MH/s%n", nCpu, mhsCpu);

		if (gpu != null) {
			long g0 = System.nanoTime();
			long gEnd = g0 + 3_000_000_000L;
			long gTot = 0;
			long gCur = 10_000_000L;
			while (System.nanoTime() < gEnd) {
				gpu.ejecutarLote(t, gCur, 4_194_304, verif);
				gTot += 4_194_304;
				gCur += 4_194_304;
			}
			double mhsGpu = (gTot / ((System.nanoTime() - g0) / 1e9)) / 1e6;
			System.out.printf("  2) iGPU OpenCL 3.0 (%s): %6.2f MH/s%n", gpu.deviceName, mhsGpu);

			AtomicBoolean hStop = new AtomicBoolean(false);
			AtomicLong hc = new AtomicLong(0), hg = new AtomicLong(0);
			Thread[] hThs = new Thread[nCpu];
			long h0 = System.nanoTime();
			for (int i = 0; i < nCpu; i++) {
				final long base = (long) i * 150_000_000L;
				hThs[i] = new Thread(() -> {
					long cur = base;
					while (!hStop.get()) {
						buscarRangoCpuEscalar(t, cur, 262144, hStop);
						hc.addAndGet(262144);
						cur += 262144;
					}
				});
				hThs[i].start();
			}
			Thread gTh = new Thread(() -> {
				try {
					long cur = 1_500_000_000L;
					while (!hStop.get()) {
						gpu.ejecutarLote(t, cur, 4_194_304, verif);
						hg.addAndGet(4_194_304);
						cur += 4_194_304;
					}
				} catch (Throwable ex) {
					ex.printStackTrace();
				}
			});
			gTh.setPriority(Thread.MAX_PRIORITY);
			gTh.start();
			Thread.sleep(3500);
			hStop.set(true);
			for (Thread th : hThs) th.join();
			gTh.join();
			double seg = (System.nanoTime() - h0) / 1e9;
			double mc = (hc.get() / seg) / 1e6, mg = (hg.get() / seg) / 1e6;
			System.out.printf("  3) Hibrido (%dT CPU + iGPU):             %6.2f MH/s (CPU: %.2f + iGPU: %.2f)%n",
					nCpu, mc + mg, mc, mg);
		}
	}

	private static void minarDesdeCero(MotorOpenClGpu gpu, BloqueBitcoin bloque, int cpuThreads) throws Throwable {
		TrabajoCabecera t = new TrabajoCabecera(bloque);
		CifradoSha256ProtocoloBitcoin verif = new CifradoSha256ProtocoloBitcoin();
		if (gpu != null) {
			gpu.prepararTrabajo(t);
		}

		System.out.println("==========================================================================");
		System.out.println("JAVA 26: MINADO REAL DESDE NONCE = 0 (SIN UI · CPU + iGPU)");
		System.out.println("==========================================================================");
		System.out.println("Bloque objetivo : " + bloque.nombre);
		System.out.println("Prev Block      : " + bloque.hashBloqueAnterior);
		System.out.println("Merkle Root     : " + bloque.merkleRoot);
		System.out.println("Timestamp (UTC) : " + bloque.marcaDeTiempo + " (0x" + bloque.getMarcaDeTiempoHex() + ")");
		System.out.println("Bits (Target)   : 0x" + bloque.getBitsHex());
		System.out.println("Target          : " + Binario.bytesToHex(t.targetBE));
		System.out.println("Motores activos : " + cpuThreads + " hilos CPU (Escalar Midstate)"
				+ (gpu != null ? " + " + gpu.deviceName + " (" + gpu.computeUnits + " CUs OpenCL 3.0)" : ""));
		System.out.println("Iniciando busqueda exhaustiva desde nonce = 0...\n");

		buscarRangoCpuEscalar(t, 0, 131072, null);
		if (gpu != null) {
			gpu.ejecutarLote(t, 0, 1_048_576, verif);
		}

		final AtomicLong nextNonce = new AtomicLong(0L);
		final AtomicBoolean encontrado = new AtomicBoolean(false);
		final AtomicLong nonceGanador = new AtomicLong(-1L);
		final String[] ganadorQuien = new String[1];
		final AtomicLong hashesCpu = new AtomicLong(0L);
		final AtomicLong hashesGpu = new AtomicLong(0L);

		final int cpuBatch = 524_288;
		final int gpuBatch = 4_194_304;

		final long tInicio = System.nanoTime();

		Thread[] workersCpu = new Thread[cpuThreads];
		for (int i = 0; i < cpuThreads; i++) {
			final int id = i + 1;
			workersCpu[i] = new Thread(() -> {
				while (!encontrado.get()) {
					long start = nextNonce.getAndAdd(cpuBatch);
					if (start > CifradoSha256ProtocoloBitcoin.MAX_NONCE) break;
					long len = Math.min(cpuBatch, CifradoSha256ProtocoloBitcoin.MAX_NONCE - start + 1);
					long hit = buscarRangoCpuEscalar(t, start, len, encontrado);
					hashesCpu.addAndGet(len);
					if (hit >= 0) {
						if (encontrado.compareAndSet(false, true)) {
							nonceGanador.set(hit);
							ganadorQuien[0] = "CPU Escalar (Hilo #" + id + ")";
						}
						break;
					}
				}
			}, "CPU-Worker-" + id);
			workersCpu[i].start();
		}

		Thread workerGpu = null;
		if (gpu != null) {
			workerGpu = new Thread(() -> {
				try {
					while (!encontrado.get()) {
						long start = nextNonce.getAndAdd(gpuBatch);
						if (start > CifradoSha256ProtocoloBitcoin.MAX_NONCE) break;
						int len = (int) Math.min(gpuBatch, CifradoSha256ProtocoloBitcoin.MAX_NONCE - start + 1);
						int aligned = ((len + 255) / 256) * 256;
						long hit = gpu.ejecutarLote(t, start, aligned, verif);
						hashesGpu.addAndGet(len);
						if (hit >= 0) {
							if (encontrado.compareAndSet(false, true)) {
								nonceGanador.set(hit);
								ganadorQuien[0] = "iGPU OpenCL (" + gpu.deviceName + ")";
							}
							break;
						}
					}
				} catch (Throwable ex) {
					ex.printStackTrace();
				}
			}, "iGPU-OpenCL");
			workerGpu.setPriority(Thread.MAX_PRIORITY);
			workerGpu.start();
		}

		while (!encontrado.get()) {
			Thread.sleep(2000);
			if (encontrado.get()) break;
			double seg = (System.nanoTime() - tInicio) / 1e9;
			long hC = hashesCpu.get(), hG = hashesGpu.get(), hTot = hC + hG;
			double pct = (100.0 * Math.min(hTot, bloque.nonce)) / Math.max(1L, bloque.nonce);
			System.out.printf("  [%5.1fs] Progreso: %5.1f%% | Nonces: %,13d | Total: %6.2f MH/s (CPU: %5.2f + iGPU: %5.2f)%n",
					seg, pct, hTot, (hTot / seg) / 1e6, (hC / seg) / 1e6, (hG / seg) / 1e6);
		}

		for (Thread th : workersCpu) th.join();
		if (workerGpu != null) workerGpu.join();

		double totalSeg = (System.nanoTime() - tInicio) / 1e9;
		long hC = hashesCpu.get(), hG = hashesGpu.get(), hTot = hC + hG;
		long nWin = nonceGanador.get();

		System.out.println("\n==========================================================================");
		if (nWin >= 0) {
			ResultadoVerificacion rv = verif.inspeccionarCabecera(
					bloque.version, bloque.hashBloqueAnterior, bloque.merkleRoot,
					bloque.marcaDeTiempo, bloque.bits, nWin);
			System.out.println("BLOQUE EXTRAIDO REALMENTE DESDE NONCE = 0 (JAVA 26)!");
			System.out.println("Encontrado por     : " + ganadorQuien[0]);
			System.out.printf("Nonce encontrado   : %,d (0x%s)%n", nWin, Binario.uint32AHex(nWin));
			System.out.printf("Nonce historico    : %,d (0x%s) -> %s%n",
					bloque.nonce, bloque.getNonceHex(),
					nWin == bloque.nonce ? "COINCIDE EXACTAMENTE" : "OTRO NONCE VALIDO");
			System.out.println("Hash calculado     : " + rv.getHashFinalBEHex());
			System.out.println("Hash historico     : " + bloque.hashEsperado);
			System.out.println("Hash coincide      : " + rv.getHashFinalBEHex().equalsIgnoreCase(bloque.hashEsperado));
			System.out.println("PoW (Hash < Target): " + rv.cumpleDificultad);
			System.out.printf("Tiempo total       : %.2f segundos (%.2f minutos)%n", totalSeg, totalSeg / 60.0);
			System.out.printf("Hashes procesados  : %,d (CPU: %,d [%.1f%%] | iGPU: %,d [%.1f%%])%n",
					hTot, hC, 100.0 * hC / Math.max(1, hTot), hG, 100.0 * hG / Math.max(1, hTot));
			System.out.printf("Potencia sostenida : %.2f MH/s TOTAL  (CPU: %.2f MH/s + iGPU: %.2f MH/s)%n",
					(hTot / totalSeg) / 1e6, (hC / totalSeg) / 1e6, (hG / totalSeg) / 1e6);
		}
		System.out.println("==========================================================================");
	}

	public static void main(String[] args) throws Throwable {
		String modo = args.length > 0 ? args[0] : "--bench";
		int cpuThreads = args.length > 1 ? Integer.parseInt(args[1]) : Runtime.getRuntime().availableProcessors();

		MotorOpenClGpu gpu = null;
		try {
			gpu = new MotorOpenClGpu();
			System.out.println("Java " + System.getProperty("java.version") + " | CPU: "
					+ Runtime.getRuntime().availableProcessors() + " hilos | iGPU: "
					+ gpu.deviceName + " (" + gpu.computeUnits + " CUs @ " + gpu.maxClockMHz + " MHz)\n");
		} catch (Throwable ex) {
			System.out.println("OpenCL iGPU no disponible (" + ex.getMessage() + "); usando solo CPU.\n");
		}

		try {
			switch (modo) {
				case "--bench":
					selfTest(gpu);
					benchmark(gpu);
					break;
				case "--mine-genesis":
					minarDesdeCero(gpu, ValidacionBloques.BLOQUES_REALES[0], cpuThreads);
					break;
				case "--mine-100000":
					minarDesdeCero(gpu, BLOQUE_100000, cpuThreads);
					break;
				case "--mine-righto":
					minarDesdeCero(gpu, ValidacionBloques.BLOQUES_REALES[2], cpuThreads);
					break;
				case "--mine-actual":
					minarDesdeCero(gpu, ValidacionBloques.BLOQUES_REALES[5], cpuThreads);
					break;
				default:
					System.out.println("Modos: --bench | --mine-genesis | --mine-100000 | --mine-righto | --mine-actual");
					break;
			}
		} finally {
			if (gpu != null) {
				gpu.close();
			}
		}
	}

}
