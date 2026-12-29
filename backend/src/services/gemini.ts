import type {
  Env,
  GrammarCorrection,
  ImageAnalysisResult,
  QuizQuestion,
  RuntimeConfig,
  SentenceAnalysis,
  WordDetailsDto,
} from "../types";

export class UpstreamGeminiError extends Error {
  constructor(
    message: string,
    public readonly statusCode: number = 502
  ) {
    super(message);
    this.name = "UpstreamGeminiError";
  }
}

interface GeminiResponse {
  candidates?: Array<{
    content?: {
      parts?: Array<{ text?: string }>;
    };
  }>;
}

interface GeminiErrorEnvelope {
  error?: { message?: string };
}

export function extractJsonObject(text: string): string | null {
  const start = text.indexOf("{");
  const end = text.lastIndexOf("}");
  if (start === -1 || end === -1 || end <= start) return null;
  return text.slice(start, end + 1);
}

function normalizeDifficulty(value: string | undefined): "beginner" | "intermediate" | "advanced" {
  const v = value?.trim().toLowerCase();
  if (v === "beginner") return "beginner";
  if (v === "advanced") return "advanced";
  return "intermediate";
}

export class GeminiProxyService {
  private readonly fetchFn: typeof fetch;

  constructor(
    private readonly env: Env,
    private readonly config: RuntimeConfig,
    fetchFn?: typeof fetch
  ) {
    this.fetchFn = fetchFn ?? ((input, init) => fetch(input, init));
  }

  private async generateContent(
    parts: Array<Record<string, unknown>>,
    disableSafetyBlocks = false
  ): Promise<string> {
    const apiKey = this.env.GEMINI_API_KEY?.trim();
    if (!apiKey) {
      throw new UpstreamGeminiError("Server GEMINI_API_KEY is not configured.", 503);
    }

    const payload: Record<string, unknown> = {
      contents: [{ parts }],
      generationConfig: {
        responseMimeType: "application/json",
      },
    };

    if (disableSafetyBlocks) {
      payload.safetySettings = [
        "HARM_CATEGORY_SEXUALLY_EXPLICIT",
        "HARM_CATEGORY_HATE_SPEECH",
        "HARM_CATEGORY_HARASSMENT",
        "HARM_CATEGORY_DANGEROUS_CONTENT",
      ].map((category) => ({ category, threshold: "BLOCK_NONE" }));
    }

    const url = `${this.config.geminiBaseUrl}/v1beta/models/${encodeURIComponent(this.config.geminiModel)}:generateContent`;

    let res: Response;
    try {
      const doFetch = this.fetchFn;
      res = await doFetch(url, {
        method: "POST",
        headers: {
          "x-goog-api-key": apiKey,
          "Content-Type": "application/json",
        },
        body: JSON.stringify(payload),
      });
    } catch (err) {
      const msg = err instanceof Error ? err.message : "Network error";
      throw new UpstreamGeminiError(`Failed to reach Gemini upstream: ${msg}`, 502);
    }

    const rawBody = await res.text();
    if (!res.ok) {
      let detail = `HTTP ${res.status}`;
      try {
        const parsedErr = JSON.parse(rawBody) as GeminiErrorEnvelope;
        if (parsedErr.error?.message) detail = parsedErr.error.message;
      } catch {
        // ignore parse error
      }
      throw new UpstreamGeminiError(`Upstream AI error: ${detail}`, 502);
    }

    let parsed: GeminiResponse;
    try {
      parsed = JSON.parse(rawBody) as GeminiResponse;
    } catch {
      throw new UpstreamGeminiError("Unexpected non-JSON response from upstream AI.", 502);
    }

    const text = parsed.candidates?.[0]?.content?.parts
      ?.map((p) => p.text ?? "")
      .join("\n")
      .trim();

    if (!text) {
      throw new UpstreamGeminiError("Upstream AI returned an empty response.", 502);
    }
    return text;
  }

  async correctGrammar(sentence: string): Promise<GrammarCorrection> {
    const prompt = [
      "You are an English grammar expert. Analyze the following sentence and provide corrections.",
      "",
      `Sentence: "${sentence}"`,
      "",
      "Please provide a JSON response with the following structure:",
      "{",
      '  "correctedSentence": "the fully corrected sentence",',
      '  "corrections": [',
      "    {",
      '      "original": "incorrect part",',
      '      "corrected": "corrected part",',
      '      "explanation": "brief explanation of the error"',
      "    }",
      "  ]",
      "}",
      "",
      "If the sentence is already correct, return the same sentence with an empty corrections array.",
      "If the sentence has asterisk (*) in the beginning and end, keep it as it is.",
    ].join("\n");

    const raw = await this.generateContent([{ text: prompt }], true);
    const jsonStr = extractJsonObject(raw);
    if (!jsonStr) {
      return { correctedSentence: sentence, corrections: [] };
    }
    try {
      const parsed = JSON.parse(jsonStr) as Partial<GrammarCorrection>;
      return {
        correctedSentence:
          typeof parsed.correctedSentence === "string" && parsed.correctedSentence.trim()
            ? parsed.correctedSentence
            : sentence,
        corrections: Array.isArray(parsed.corrections)
          ? parsed.corrections.map((c) => ({
              original: String(c?.original ?? ""),
              corrected: String(c?.corrected ?? ""),
              explanation: String(c?.explanation ?? ""),
            }))
          : [],
      };
    } catch {
      return { correctedSentence: sentence, corrections: [] };
    }
  }

  async analyzeSentence(sentence: string, targetLanguage: string): Promise<SentenceAnalysis> {
    const prompt = [
      "You are an English language expert. Analyze the following sentence and provide detailed information.",
      "",
      `Sentence: "${sentence}"`,
      "",
      "Please provide a JSON response with the following structure:",
      "{",
      '  "meaning": "a clear and concise explanation of what the sentence means",',
      '  "difficulty": "beginner" or "intermediate" or "advanced",',
      '  "category": "the grammar category or topic (e.g., \'Present Tense\', \'Conditionals\', \'Relative Clauses\', \'Questions\', \'Passive Voice\', etc.)",',
      `  "translation": "translation to ${targetLanguage} if helpful, otherwise omit this field"`,
      "}",
      "",
      "Determine the difficulty based on:",
      "- beginner: simple sentences with basic vocabulary and grammar",
      "- intermediate: sentences with more complex structures, idioms, or moderate vocabulary",
      "- advanced: sentences with sophisticated grammar, advanced vocabulary, or complex constructions",
      "",
      "Choose an appropriate category that best describes the grammar pattern or topic.",
    ].join("\n");

    const raw = await this.generateContent([{ text: prompt }]);
    const jsonStr = extractJsonObject(raw);
    if (!jsonStr) {
      throw new UpstreamGeminiError("Failed to parse sentence analysis response.");
    }
    let parsed: Partial<SentenceAnalysis>;
    try {
      parsed = JSON.parse(jsonStr) as Partial<SentenceAnalysis>;
    } catch {
      throw new UpstreamGeminiError("Failed to parse sentence analysis JSON.");
    }

    return {
      meaning: String(parsed.meaning ?? ""),
      difficulty: normalizeDifficulty(parsed.difficulty),
      category: typeof parsed.category === "string" && parsed.category.trim() ? parsed.category : "General",
      translation: typeof parsed.translation === "string" ? parsed.translation : undefined,
    };
  }

  async generateWordDetails(word: string): Promise<WordDetailsDto[]> {
    const prompt = [
      "You are an English dictionary for learners. Define the following word and provide an example sentence for each of its major meanings (e.g. as a noun, verb, etc).",
      "",
      `Word: "${word}"`,
      "",
      "Please provide a JSON response with the following structure:",
      "{",
      '  "definitions": [',
      "    {",
      `      "word": "${word}",`,
      '      "definition": "simple and understandable definition",',
      '      "example": "a clear example sentence using the word",',
      '      "partOfSpeech": "noun/verb/adjective/etc",',
      '      "difficulty": "beginner" or "intermediate" or "advanced"',
      "    }",
      "  ]",
      "}",
      "",
      "Keep the definitions simple and capable of being understood by an English learner. If the word has multiple distinct meanings or parts of speech, include them as separate items in the array.",
    ].join("\n");

    const raw = await this.generateContent([{ text: prompt }]);
    const jsonStr = extractJsonObject(raw);
    if (!jsonStr) {
      throw new UpstreamGeminiError("Failed to parse word details response.");
    }
    let parsed: { definitions?: Partial<WordDetailsDto>[] };
    try {
      parsed = JSON.parse(jsonStr) as { definitions?: Partial<WordDetailsDto>[] };
    } catch {
      throw new UpstreamGeminiError("Failed to parse word details JSON.");
    }
    const defs = Array.isArray(parsed.definitions) ? parsed.definitions : [];
    return defs.map((item) => ({
      word: typeof item.word === "string" && item.word.trim() ? item.word : word,
      definition: String(item.definition ?? ""),
      example: String(item.example ?? ""),
      partOfSpeech: typeof item.partOfSpeech === "string" && item.partOfSpeech.trim() ? item.partOfSpeech : "word",
      difficulty: normalizeDifficulty(item.difficulty),
    }));
  }

  async generateQuiz(count: number, difficulty: string): Promise<QuizQuestion[]> {
    const prompt = [
      `You are an English teacher creating a vocabulary quiz. Create a multiple-choice quiz with ${count} questions for a student at the "${difficulty}" level.`,
      "",
      "For each question:",
      "1. Select a word that is interesting and appropriate for this level.",
      '2. Create a question (e.g., "What is the definition of X?").',
      "3. Provide 4 distinct options. One must be the correct definition, others should be plausible distractors.",
      "4. Indicate which option is the correct answer.",
      "5. Provide the definition of the word.",
      "6. Provide an example sentence using the word.",
      "",
      "Please provide a JSON response with the following structure:",
      "{",
      '  "questions": [',
      "    {",
      '      "word": "the word being tested",',
      '      "question": "The question text",',
      '      "options": ["Option 1", "Option 2", "Option 3", "Option 4"],',
      '      "correctAnswer": "The text of the correct option",',
      '      "definition": "The definition",',
      '      "example": "Example sentence"',
      "    }",
      "  ]",
      "}",
      "",
      "Ensure the JSON is valid.",
    ].join("\n");

    const raw = await this.generateContent([{ text: prompt }]);
    const jsonStr = extractJsonObject(raw);
    if (!jsonStr) {
      throw new UpstreamGeminiError("Failed to parse quiz response.");
    }
    let parsed: { questions?: Partial<QuizQuestion>[] };
    try {
      parsed = JSON.parse(jsonStr) as { questions?: Partial<QuizQuestion>[] };
    } catch {
      throw new UpstreamGeminiError("Failed to parse quiz JSON.");
    }
    const questions = Array.isArray(parsed.questions) ? parsed.questions : [];
    if (questions.length === 0) {
      throw new UpstreamGeminiError("Quiz response contained no questions.");
    }
    return questions.map((q) => ({
      word: String(q.word ?? ""),
      question: String(q.question ?? ""),
      options: Array.isArray(q.options) ? q.options.map((o) => String(o)) : [],
      correctAnswer: String(q.correctAnswer ?? ""),
      definition: String(q.definition ?? ""),
      example: String(q.example ?? ""),
    }));
  }

  async analyzeImage(base64Jpeg: string, targetLanguage: string): Promise<ImageAnalysisResult> {
    const prompt = [
      "Act as an expert English teacher. Analyze the text in this image.",
      "",
      "Please provide a JSON response with the following structure:",
      "{",
      '  "sentences": [',
      "    {",
      '      "original": "The original sentence found in the text",',
      `      "translation": "Translation of the sentence into ${targetLanguage}",`,
      '      "explanation": "A clear, simple explanation of the grammar and meaning of the sentence."',
      "    }",
      "  ]",
      "}",
      "",
      "If the text contains multiple sentences, break them down individually.",
      "If there is no text, return an empty array.",
      "Ensure the JSON is valid.",
    ].join("\n");

    const raw = await this.generateContent([
      {
        inlineData: {
          mimeType: "image/jpeg",
          data: base64Jpeg,
        },
      },
      { text: prompt },
    ]);

    const jsonStr = extractJsonObject(raw);
    if (!jsonStr) {
      return { sentences: [] };
    }
    try {
      const parsed = JSON.parse(jsonStr) as Partial<ImageAnalysisResult>;
      return {
        sentences: Array.isArray(parsed.sentences)
          ? parsed.sentences.map((s) => ({
              original: String(s?.original ?? ""),
              translation: String(s?.translation ?? ""),
              explanation: String(s?.explanation ?? ""),
            }))
          : [],
      };
    } catch {
      return { sentences: [] };
    }
  }
}
