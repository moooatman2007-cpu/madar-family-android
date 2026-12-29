import { normalizeArabicHtrTextV1 } from "./assessment_text_normalization.ts";

function assert(condition: unknown, message: string): asserts condition {
  if (!condition) throw new Error(message);
}

Deno.test("Arabic HTR normalizer preserves dots, hamza, diacritics, Arabic and Western digits", () => {
  const source = "أَسْئِلَةٌ: ١٢٣ / 456، لا تُحذف النقط أو التشكيل.";
  const result = normalizeArabicHtrTextV1(source);
  assert(result.text === source, "source Unicode sequence must remain byte-for-codepoint identical");
  assert(result.normalization === "IDENTITY_PRESERVING", "normalization strategy must be explicit");
  assert(result.code_point_length === Array.from(source).length, "code point length must be correct");
});

Deno.test("Arabic HTR normalizer preserves multiline, symbols, and emoji code points", () => {
  const source = "الإجابة:\r\nس = ١٢ + x²\n😀";
  const result = normalizeArabicHtrTextV1(source);
  assert(result.text === source, "line endings and symbols must be preserved");
  assert(result.code_point_length === Array.from(source).length, "Unicode code point length mismatch");
});

Deno.test("Arabic HTR normalizer rejects oversized or invalid data", () => {
  let rejected = false;
  try { normalizeArabicHtrTextV1("x".repeat(200_001)); } catch { rejected = true; }
  assert(rejected, "oversized OCR text must be rejected");
  rejected = false;
  try { normalizeArabicHtrTextV1(42); } catch { rejected = true; }
  assert(rejected, "non-string OCR must be rejected");
});
