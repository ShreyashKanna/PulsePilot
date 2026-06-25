import "dotenv/config";
import { createServer } from "node:http";

const PORT = Number(process.env.PORT || 8787);
const GEMINI_API_KEY = process.env.GEMINI_API_KEY;
const GEMINI_MODEL = process.env.GEMINI_MODEL || "gemini-2.5-flash";

const GEMINI_URL = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(
  GEMINI_MODEL
)}:generateContent`;

function sendJson(res, status, data) {
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store",
    "X-Content-Type-Options": "nosniff",
  });

  res.end(JSON.stringify(data));
}

async function readJsonBody(req) {
  let raw = "";

  for await (const chunk of req) {
    raw += chunk;

    if (Buffer.byteLength(raw, "utf8") > 20_000) {
      const error = new Error("Request body is too large");
      error.statusCode = 413;
      throw error;
    }
  }

  try {
    return raw ? JSON.parse(raw) : {};
  } catch {
    const error = new Error("Invalid JSON body");
    error.statusCode = 400;
    throw error;
  }
}

function extractGeminiAnswer(data) {
  const parts = data?.candidates?.[0]?.content?.parts || [];
  const text = parts
    .map((part) => part.text)
    .filter(Boolean)
    .join("\n")
    .trim();

  return text;
}

async function askGemini(question, context) {
  const response = await fetch(GEMINI_URL, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      "X-goog-api-key": GEMINI_API_KEY,
    },
    body: JSON.stringify({
      systemInstruction: {
        parts: [
          {
            text:
              "You are PulsePilot, a concise and encouraging productivity, fitness, and nutrition coach. " +
              "Use only the user's provided PulsePilot context. Do not invent data. " +
              "Do not diagnose medical conditions or give unsafe diet advice. " +
              "If the question involves medical risk, eating disorders, injury, or severe symptoms, recommend speaking with a qualified professional. " +
              "Give a practical answer with 1 to 3 clear next actions.",
          },
        ],
      },
      contents: [
        {
          role: "user",
          parts: [
            {
              text: `PulsePilot context:\n${context}\n\nUser question:\n${question}`,
            },
          ],
        },
      ],
      generationConfig: {
        temperature: 0.4,
        maxOutputTokens: 350,
      },
    }),
  });

  const data = await response.json().catch(() => null);

  if (!response.ok) {
    const message =
      data?.error?.message ||
      `Gemini API request failed with status ${response.status}`;

    const error = new Error(message);
    error.statusCode = response.status;
    throw error;
  }

  const answer = extractGeminiAnswer(data);

  if (!answer) {
    throw new Error("Gemini returned no answer");
  }

  return answer;
}

createServer(async (req, res) => {
  const url = new URL(req.url, `http://${req.headers.host}`);

  if (req.method === "GET" && url.pathname === "/health") {
    return sendJson(res, 200, { ok: true });
  }

  if (req.method !== "POST" || url.pathname !== "/coach") {
    return sendJson(res, 404, { error: "Not found" });
  }

  if (!GEMINI_API_KEY) {
    return sendJson(res, 503, {
      error: "GEMINI_API_KEY is missing. Add it to your .env file.",
    });
  }

  try {
    const body = await readJsonBody(req);

    const question = String(body.question || "").trim();
    const context = String(body.context || "").trim();

    if (!question) {
      return sendJson(res, 400, { error: "Question is required" });
    }

    const answer = await askGemini(
      question.slice(0, 1000),
      context.slice(0, 4000)
    );

    return sendJson(res, 200, { answer });
  } catch (error) {
    const statusCode = error.statusCode || 500;

    return sendJson(res, statusCode, {
      error: error.message || "Could not generate coaching response",
    });
  }
}).listen(PORT, () => {
  console.log(`PulsePilot backend running on port ${PORT}`);
});