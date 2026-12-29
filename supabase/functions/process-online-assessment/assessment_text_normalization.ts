/**
 * Non-destructive Arabic HTR text gate.
 *
 * This deliberately performs no lossy Arabic normalization: no removal of dots, tashkeel,
 * hamza, punctuation, western/Arabic-Indic digits, signs, fractions, or scientific symbols.
 * It preserves the exact Unicode sequence so uncertainty offsets and teacher evidence remain
 * anchored to the provider transcript. Any future display/search normalization must be stored
 * separately from the source transcript and must never replace it.
 */
export interface PreservedArabicHtrTextV1 {
  text: string;
  code_point_length: number;
  normalization: "IDENTITY_PRESERVING";
}

export function normalizeArabicHtrTextV1(value: unknown): PreservedArabicHtrTextV1 {
  if (typeof value !== "string") throw new Error("ARABIC_HTR_TEXT_INVALID");
  if (value.length > 200_000) throw new Error("ARABIC_HTR_TEXT_TOO_LARGE");

  let codePointLength = 0;
  for (const character of value) {
    const point = character.codePointAt(0);
    if (point === undefined || (point >= 0xD800 && point <= 0xDFFF)) {
      throw new Error("ARABIC_HTR_TEXT_INVALID_UNICODE");
    }
    codePointLength++;
  }

  return {
    text: value,
    code_point_length: codePointLength,
    normalization: "IDENTITY_PRESERVING",
  };
}
