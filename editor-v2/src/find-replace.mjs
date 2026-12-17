export function findTextMatches(blocks, query) {
  const needle = String(query || "").toLocaleLowerCase();
  if (!needle) return [];
  const matches = [];
  for (
    let blockIndex = 0;
    blockIndex < (Array.isArray(blocks) ? blocks.length : 0);
    blockIndex += 1
  ) {
    const block = blocks[blockIndex];
    const text = String(block?.text || "");
    const lower = text.toLocaleLowerCase();
    let offset = 0;
    while (offset <= lower.length - needle.length) {
      const index = lower.indexOf(needle, offset);
      if (index < 0) break;
      const positions = block.positions || [];
      const from = Number(positions[index]);
      const to = Number(positions[index + needle.length - 1]) + 1;
      if (Number.isFinite(from) && Number.isFinite(to) && to > from) {
        matches.push({
          blockIndex,
          offset: index,
          from,
          to,
        });
      }
      offset = index + Math.max(1, needle.length);
    }
  }
  return matches;
}

export function nextTextMatch(blocks, query, afterPosition = -1) {
  const matches = findTextMatches(blocks, query);
  if (!matches.length) return null;
  return (
    matches.find((match) => match.from > Number(afterPosition)) ||
    matches[0]
  );
}

export function previousTextMatch(blocks, query, beforePosition = Infinity) {
  const matches = findTextMatches(blocks, query);
  if (!matches.length) return null;
  for (let index = matches.length - 1; index >= 0; index -= 1) {
    if (matches[index].from < Number(beforePosition)) {
      return matches[index];
    }
  }
  return matches[matches.length - 1];
}

export function replacementRanges(matches, replacement) {
  return (Array.isArray(matches) ? matches : [])
    .slice()
    .sort((left, right) => right.from - left.from)
    .map((match) => ({
      from: match.from,
      to: match.to,
      replacement: String(replacement ?? ""),
    }));
}
