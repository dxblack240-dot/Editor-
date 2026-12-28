export interface Env {
  ASSETS: Fetcher;
  GEMINI_API_KEY?: string;
}

interface ScriptRequest {
  topic?: string;
  tone?: string;
}

const WHISPER_MODELS = [
  {
    id: 'tiny-multi',
    label: 'Tiny Ringan (75 MB)',
    license: 'MIT',
    url: 'https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin',
  },
  {
    id: 'base-multi',
    label: 'Base Multibahasa (148 MB)',
    license: 'MIT',
    url: 'https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base.bin',
  },
  {
    id: 'base-id',
    label: 'Base Indonesia Fine-tune (148 MB)',
    license: 'MIT',
    url: 'https://huggingface.co/Sparkplugx1904/Indonesia-Whisper-GGML/resolve/main/ggml-base.bin',
  },
];

function json(data: unknown, status = 200): Response {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      'content-type': 'application/json; charset=utf-8',
      'access-control-allow-origin': '*',
      'access-control-allow-methods': 'GET, POST, OPTIONS',
      'access-control-allow-headers': 'content-type',
    },
  });
}

function generateLocalIndonesianScript(topic: string, tone: string): string[] {
  const clean = topic.trim() || 'Video Keren';
  switch (tone) {
    case 'cinematic':
      return [
        `Sebuah cerita tentang ${clean}`,
        'Setiap detik punya momen berharga',
        'Biarkan visual yang berbicara',
        'Mulai karyamu hari ini',
      ];
    case 'edukasi':
      return [
        `Cara cepat memahami ${clean}`,
        'Langkah 1: Siapkan konsep utamanya',
        'Langkah 2: Potong rapi mengikuti beat',
        'Sekarang giliranmu praktik!',
      ];
    case 'jualan':
      return [
        `Cari ${clean} terbaik?`,
        'Kualitas mantap, hasil maksimal',
        'Cocok buat kreator dan pemula',
        'Cek sekarang sebelum kehabisan!',
      ];
    default:
      return [
        `STOP scroll! Ini dia ${clean}`,
        'Rahasia simpel yang jarang orang tahu',
        'Coba cara ini, hasilnya langsung beda',
        'Simpan & bagikan ke temanmu!',
      ];
  }
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);

    if (request.method === 'OPTIONS') {
      return json({ ok: true });
    }

    if (url.pathname === '/api/health') {
      return json({
        ok: true,
        service: 'capcut-editor-studio',
        privacy: 'no-video-upload',
        geminiProxyConfigured: Boolean(env.GEMINI_API_KEY),
      });
    }

    if (url.pathname === '/api/models') {
      return json({ models: WHISPER_MODELS });
    }

    if (url.pathname === '/api/ai/script' && request.method === 'POST') {
      const body = (await request.json().catch(() => ({}))) as ScriptRequest;
      const topic = (body.topic ?? '').slice(0, 200);
      const tone = (body.tone ?? 'viral').toLowerCase();

      if (env.GEMINI_API_KEY) {
        try {
          const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${encodeURIComponent(env.GEMINI_API_KEY)}`;
          const prompt = `Buat naskah video pendek bahasa Indonesia gaya ${tone} untuk topik: "${topic || 'Video Kreatif'}". Balas hanya 4 baris pendek (maksimal 9 kata per baris), tanpa markdown.`;
          const res = await fetch(endpoint, {
            method: 'POST',
            headers: { 'content-type': 'application/json' },
            body: JSON.stringify({ contents: [{ parts: [{ text: prompt }] }] }),
          });
          if (res.ok) {
            const payload = (await res.json()) as {
              candidates?: Array<{ content?: { parts?: Array<{ text?: string }> } }>;
            };
            const text = payload.candidates?.[0]?.content?.parts?.[0]?.text ?? '';
            const lines = text
              .split('\n')
              .map((l) => l.replace(/^[-*•\d.)\s]+/, '').trim())
              .filter(Boolean)
              .slice(0, 4);
            if (lines.length > 0) {
              return json({ source: 'gemini-live', lines });
            }
          }
        } catch (err) {
          console.log(JSON.stringify({ level: 'warn', msg: 'gemini_proxy_fallback', err: String(err) }));
        }
      }

      return json({
        source: 'worker-local-free',
        lines: generateLocalIndonesianScript(topic, tone),
      });
    }

    return env.ASSETS.fetch(request);
  },
};
