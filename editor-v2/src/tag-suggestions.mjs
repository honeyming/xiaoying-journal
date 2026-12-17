function clean(value) {
  return String(value || "").trim();
}

function normalizeTag(value) {
  return clean(value)
    .replace(/^#+/, "")
    .toLocaleLowerCase();
}

export function suggestTags(text, vocabulary, options = {}) {
  const source = clean(text).toLocaleLowerCase();
  const excluded = new Set(
    (Array.isArray(options.exclude) ? options.exclude : [])
      .map(normalizeTag),
  );
  const limit = Math.max(0, Math.min(3, Number(options.limit) || 3));
  if (!source || limit === 0) return [];

  const tags = new Map();
  (Array.isArray(vocabulary) ? vocabulary : []).forEach((item) => {
    const raw = typeof item === "string" ? item : item?.tag;
    const tag = clean(raw);
    const key = normalizeTag(tag);
    if (!key || excluded.has(key)) return;
    const count = typeof item === "object"
      ? Math.max(1, Number(item.count) || 1)
      : 1;
    const previous = tags.get(key);
    if (previous) {
      previous.count = Math.max(previous.count, count);
      return;
    }
    tags.set(key, { tag, key, count });
  });

  return [...tags.values()]
    .map((item) => {
      const first = source.indexOf(item.key);
      if (first < 0) return null;
      let occurrences = 0;
      let cursor = 0;
      while (cursor < source.length) {
        const found = source.indexOf(item.key, cursor);
        if (found < 0) break;
        occurrences += 1;
        cursor = found + Math.max(1, item.key.length);
      }
      return {
        tag: item.tag,
        score: occurrences * 100 +
          Math.min(item.key.length, 12) * 2 +
          Math.min(item.count, 20),
      };
    })
    .filter(Boolean)
    .sort((left, right) => right.score - left.score)
    .slice(0, limit)
    .map((item) => item.tag);
}
