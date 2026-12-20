const FACT_PATTERN =
  /https?:\/\/[^\s，。；！？]+|(?:19|20)\d{2}[-/.年]\d{1,2}(?:[-/.月]\d{1,2}日?)?|\d{1,2}:\d{2}|[“「『][^”」』]+[”」』]|\b[A-Z][A-Z0-9.-]{1,}\b|\d+(?:[.,]\d+)?%?/g;

const CLICHES = [
  "在这个快节奏的时代",
  "不禁让人",
  "值得一提的是",
  "总的来说",
  "总而言之",
  "仿佛置身于",
  "宛如一幅画卷",
  "让人流连忘返",
  "令人流连忘返",
  "岁月静好",
  "温柔了岁月",
  "惊艳了时光",
  "完美诠释",
  "意义非凡",
  "焕发出勃勃生机",
  "留下深刻印象",
  "治愈了我",
  "诗和远方",
  "仿佛在诉说着",
  "仿佛在诉说",
  "那一刻",
  "不禁让人感叹",
  "不禁感叹",
  "让人不禁",
  "内心久久不能平静",
  "仿佛时间静止",
  "时间仿佛静止",
  "大自然的鬼斧神工",
  "宛如仙境",
  "美不胜收",
  "心旷神怡",
  "岁月如歌",
  "烟火气",
  "小确幸",
  "松弛感",
  "总有一种",
  "这不仅是一次",
  "更是对生活的热爱",
  "生活的美好",
  "愿每一个",
  "奔赴山海",
  "in today's fast-paced world",
  "it is worth noting",
  "delve into",
  "a testament to",
  "tapestry of",
  "ever-evolving",
  "beacon of",
];

const SPECIFIC_PATTERN =
  /风|雨|雪|阳光|晨光|暮色|河|山|路|桥|树|花|饭|茶|咖啡|声音|香气|温度|冷|暖|车轮|脚步|窗外|灯光|水面|石头|碎石子|叶子|火车|天色|回家|回程|沉默|安静|笑|泪/g;
const REFLECTION_PATTERN =
  /想起|记得|觉得|明白|后来|只是|其实|没想到|舍不得|希望|等待|忽然|慢慢|渐渐/g;
const TRANSITION_PATTERN =
  /后来|这时|于是|但是|不过|只是|然后|回程|等到|直到|最后|反而|原来/g;
const FILLER_PATTERN =
  /其实|真的|非常|十分|不得不说|毋庸置疑|与此同时|此外|然而/g;

function clamp(value) {
  return Math.max(0, Math.min(100, Math.round(Number(value) || 0)));
}

function gradeFromScore(score) {
  return score >= 85 ? "excellent"
    : score >= 72 ? "good"
      : score >= 58 ? "review"
        : "weak";
}

function clean(value) {
  return String(value ?? "").replace(/\s+/g, " ").trim();
}

function decodeEntities(value) {
  return String(value ?? "")
    .replace(/&nbsp;/gi, " ")
    .replace(/&amp;/gi, "&")
    .replace(/&lt;/gi, "<")
    .replace(/&gt;/gi, ">")
    .replace(/&quot;/gi, '"')
    .replace(/&#39;/gi, "'");
}

function readableText(value) {
  return decodeEntities(
    String(value ?? "")
      .replace(/<!--[\s\S]*?-->/g, " ")
      .replace(/<(script|style)\b[^>]*>[\s\S]*?<\/\1>/gi, " ")
      .replace(/<br\s*\/?>/gi, " ")
      .replace(/<[^>]*>/g, " "),
  ).replace(/\s+/g, " ").trim();
}

function compactText(value) {
  return String(value ?? "")
    .toLowerCase()
    .replace(/[\s，。！？、；：,.!?;:'"“”‘’「」『』（）()【】[\]—\-…]/g, "");
}

function codePointLength(value) {
  return Array.from(String(value ?? "")).length;
}

function quotedInterior(fact) {
  return /^[“「『]/.test(fact) && /[”」』]$/.test(fact)
    ? fact.slice(1, -1)
    : fact;
}

export function extractProtectedFacts(text) {
  const source = String(text ?? "")
    .replace(/(\d)[ \t\u00a0]+(?=\d)/g, "$1");
  const matches = source.match(FACT_PATTERN) || [];
  return Array.from(new Set(matches.map((value) => value.trim())))
    .filter(Boolean);
}

function factPresent(fact, text) {
  return String(text ?? "")
    .replace(/(\d)[ \t\u00a0]+(?=\d)/g, "$1")
    .includes(quotedInterior(fact));
}

export function missingProtectedFacts(source, nextText) {
  const next = String(nextText ?? "");
  return extractProtectedFacts(source).filter(
    (fact) => !factPresent(fact, next),
  );
}

export function addedProtectedFacts(source, nextText) {
  const sourceText = String(source ?? "");
  return extractProtectedFacts(nextText).filter(
    (fact) => !factPresent(fact, sourceText),
  );
}

function sentencesOf(text) {
  const source = clean(text);
  if (!source) return [];
  return source
    .split(/[。！？!?；;\n]+/)
    .map((item) => item.trim())
    .filter(Boolean);
}

function countMatches(text, pattern) {
  return (String(text ?? "").match(pattern) || []).length;
}

function countOccurrences(text, needles) {
  const source = String(text ?? "").toLowerCase();
  let total = 0;
  for (const needle of needles) {
    const value = needle.toLowerCase();
    let from = 0;
    while (value && (from = source.indexOf(value, from)) >= 0) {
      total += 1;
      from += value.length;
    }
  }
  return total;
}

function bigramSet(text) {
  const chars = Array.from(compactText(text));
  const values = new Set();
  for (let index = 0; index < chars.length - 1; index += 1) {
    values.add(chars[index] + chars[index + 1]);
  }
  return values;
}

function repeatedPhraseCount(text, size = 4) {
  const chars = Array.from(compactText(text));
  const counts = new Map();
  for (let index = 0; index <= chars.length - size; index += 1) {
    const gram = chars.slice(index, index + size).join("");
    counts.set(gram, (counts.get(gram) || 0) + 1);
  }
  let repeated = 0;
  for (const count of counts.values()) {
    if (count > 1) repeated += count - 1;
  }
  return repeated;
}

function duplicateSentenceCount(sentences) {
  const seen = new Set();
  let duplicate = 0;
  for (const sentence of sentences) {
    const key = compactText(sentence);
    if (!key) continue;
    if (seen.has(key)) duplicate += 1;
    else seen.add(key);
  }
  return duplicate;
}

function issue(code, severity, message, detail) {
  return {
    code,
    severity,
    message,
    ...(detail === undefined ? {} : { detail }),
  };
}

function gateFromIssues(issues) {
  const blockers = issues.filter(
    (item) => item.severity === "blocker",
  );
  return {
    ready: blockers.length === 0,
    blockers,
  };
}

export function evaluateTextRewrite(
  beforeInput,
  afterInput,
  options = {},
) {
  const before = readableText(beforeInput);
  const after = readableText(afterInput);
  const beforeLength = codePointLength(before);
  const afterLength = codePointLength(after);
  const ratio = beforeLength > 0
    ? afterLength / beforeLength
    : afterLength > 0
      ? 2
      : 1;
  const allowFactChanges = options.allowFactChanges === true;
  const allowUnchangedReadableText =
    options.allowUnchangedReadableText === true;
  const removed = missingProtectedFacts(before, after);
  const added = allowFactChanges
    ? []
    : addedProtectedFacts(before, after);
  const sentences = sentencesOf(after);
  const lengths = sentences.map(codePointLength);
  const averageLength = lengths.length
    ? lengths.reduce((sum, value) => sum + value, 0) / lengths.length
    : 0;
  const longCount = lengths.filter((length) => length > 48).length;
  const longRatio = lengths.length ? longCount / lengths.length : 0;
  const runOnCount = sentences.filter(
    (sentence) =>
      codePointLength(sentence) > 70 &&
      countMatches(sentence, /[，,]/g) >= 6,
  ).length;
  const hasPunctuation = /[。！？!?；;\n]/.test(after);
  const clarity = clamp(
    100 -
      longRatio * 38 -
      Math.min(24, runOnCount * 12) -
      (afterLength > 60 && !hasPunctuation ? 24 : 0) -
      (sentences.length > 1 && averageLength > 58 ? 8 : 0) -
      (sentences.length > 1 && averageLength < 7 ? 6 : 0),
  );

  let rhythm = 82;
  if (sentences.length >= 2) {
    const variance = lengths.reduce(
      (sum, value) => sum + (value - averageLength) ** 2,
      0,
    ) / lengths.length;
    rhythm += Math.min(12, Math.sqrt(variance) * 1.4);
    const openings = sentences.map((sentence) =>
      compactText(sentence).slice(0, 2),
    );
    const repeatedOpenings = openings.length - new Set(openings).size;
    rhythm -= Math.min(18, repeatedOpenings * 6);
    if (new Set(lengths.map((value) => Math.round(value / 5))).size >= 2) {
      rhythm += 4;
    }
  } else {
    rhythm = afterLength > 55 ? 68 : 88;
  }
  rhythm = clamp(rhythm);

  const specificBefore = countMatches(before, SPECIFIC_PATTERN);
  const specificAfter = countMatches(after, SPECIFIC_PATTERN);
  const reflectionAfter = countMatches(after, REFLECTION_PATTERN);
  const transitionsAfter = countMatches(after, TRANSITION_PATTERN);
  const clicheCount = countOccurrences(after, CLICHES);
  const richness = clamp(
    68 +
      Math.min(20, specificAfter * 3) +
      Math.min(8, reflectionAfter * 3) +
      (transitionsAfter > 0 ? 3 : 0) -
      Math.min(42, clicheCount * 12) -
      Math.max(0, specificBefore - specificAfter) * 3 -
      (afterLength < 12 ? 12 : 0),
  );

  const duplicateSentences = duplicateSentenceCount(sentences);
  const repeatedPhrases = repeatedPhraseCount(after, 4);
  const fillerCount = countMatches(after, FILLER_PATTERN);
  const concision = clamp(
    100 -
      duplicateSentences * 18 -
      Math.min(24, repeatedPhrases * 3) -
      Math.max(0, fillerCount - 2) * 3 -
      (ratio > 2.4 ? 14 : ratio > 1.9 ? 6 : 0) -
      (beforeLength > 20 && ratio < 0.82 ? 8 : 0),
  );

  let fidelity = 100;
  fidelity -= removed.length * 35;
  fidelity -= added.length * 25;
  if (beforeLength > 0 && afterLength === 0) {
    fidelity = 0;
  } else {
    if (ratio < 0.58) fidelity -= 45;
    else if (ratio < 0.78) fidelity -= 20;
    else if (ratio > 3.2) fidelity -= 12;
    const beforeGrams = bigramSet(before);
    if (beforeGrams.size >= 8) {
      const afterGrams = bigramSet(after);
      let overlap = 0;
      for (const gram of beforeGrams) {
        if (afterGrams.has(gram)) overlap += 1;
      }
      const recall = overlap / beforeGrams.size;
      if (recall < 0.12) fidelity -= 15;
      else if (recall < 0.22) fidelity -= 7;
    }
  }
  fidelity = clamp(fidelity);
  let score = clamp(
    fidelity * 0.35 +
      clarity * 0.2 +
      rhythm * 0.15 +
      richness * 0.15 +
      concision * 0.15,
  );
  if (clicheCount > 0) {
    score = clamp(score - Math.min(18, clicheCount * 3));
  }

  const issues = [];
  if (
    !allowUnchangedReadableText &&
    compactText(before) &&
    compactText(before) === compactText(after)
  ) {
    issues.push(
      issue(
        "no_change",
        "blocker",
        "The rewrite returned the original text unchanged.",
      ),
    );
  }
  if (beforeLength > 0 && afterLength === 0) {
    issues.push(
      issue("empty_output", "blocker", "The rewrite produced no text."),
    );
  }
  if (removed.length) {
    issues.push(
      issue(
        "facts_removed",
        "blocker",
        `The rewrite removed protected facts: ${removed.join(", ")}.`,
        removed,
      ),
    );
  }
  if (added.length) {
    issues.push(
      issue(
        "facts_added",
        "blocker",
        `The rewrite added unsupported facts: ${added.join(", ")}.`,
        added,
      ),
    );
  }
  if (beforeLength >= 20 && ratio < 0.58) {
    issues.push(
      issue(
        "text_loss",
        "blocker",
        "The rewrite removed too much of the original content.",
      ),
    );
  }
  if (clicheCount > 0) {
    issues.push(
      issue(
        "formulaic_language",
        "warning",
        `${clicheCount} formulaic phrase(s) make the writing feel generic.`,
        clicheCount,
      ),
    );
  }
  if (duplicateSentences > 0 || repeatedPhrases >= 3) {
    issues.push(
      issue(
        "repetition",
        "warning",
        "Repeated sentences or phrases weaken rhythm and concision.",
        duplicateSentences + repeatedPhrases,
      ),
    );
  }
  if (longRatio > 0.28 || runOnCount > 0) {
    issues.push(
      issue(
        "overlong_sentences",
        "warning",
        "Several sentences are long enough to slow phone reading.",
        longCount + runOnCount,
      ),
    );
  }
  if (ratio > 2.4) {
    issues.push(
      issue(
        "excessive_expansion",
        "warning",
        "The rewrite expanded much longer than the source.",
      ),
    );
  }
  if (richness < 55) {
    issues.push(
      issue(
        "low_specificity",
        "warning",
        "Add grounded, concrete detail instead of generic phrasing.",
      ),
    );
  }
  const gate = gateFromIssues(issues);
  if (!gate.ready) score = Math.min(score, 50);

  return {
    score,
    grade: gradeFromScore(score),
    dimensions: {
      fidelity,
      clarity,
      rhythm,
      richness,
      concision,
    },
    issues,
    gate,
    metrics: {
      beforeChars: beforeLength,
      afterChars: afterLength,
      lengthRatio: Number(ratio.toFixed(2)),
      sentenceCount: sentences.length,
      averageSentenceChars: Number(averageLength.toFixed(1)),
      longSentences: longCount,
      cliches: clicheCount,
      repeatedPhrases,
      duplicateSentences,
    },
  };
}

function extractAttachmentIds(html) {
  const source = String(html ?? "");
  const ids = new Set();
  for (const match of source.matchAll(/\bdata-attachment-id="([^"]+)"/g)) {
    ids.add(match[1]);
  }
  for (const match of source.matchAll(/\bdata-media-item="([^"]+)"/g)) {
    if (!/^draft-\d+$/.test(match[1])) ids.add(match[1]);
  }
  for (const match of source.matchAll(/attachment:([A-Za-z0-9._:-]+)/g)) {
    ids.add(match[1]);
  }
  for (const match of source.matchAll(/\bdata-media-items="([^"]+)"/g)) {
    try {
      const items = JSON.parse(decodeURIComponent(match[1]));
      if (!Array.isArray(items)) continue;
      for (const item of items) {
        if (item?.attachmentId) ids.add(String(item.attachmentId));
      }
    } catch (_error) {}
  }
  return Array.from(ids).sort();
}

function layoutMetrics(input) {
  const html = String(input ?? "");
  const text = readableText(html);
  const headings = Array.from(
    html.matchAll(/<h([1-6])\b/gi),
    (match) => Number(match[1]),
  );
  const paragraphs = Array.from(
    html.matchAll(/<p\b[^>]*>([\s\S]*?)<\/p>/gi),
    (match) => readableText(match[1]),
  ).filter(Boolean);
  const paragraphLengths = paragraphs.map(codePointLength);
  const mediaCount = countMatches(
    html,
    /<(?:img|video|audio)\b/gi,
  );
  const galleryCount = countMatches(
    html,
    /\bdata-media-(?:gallery|layout)=/gi,
  );
  const componentCount = countMatches(
    html,
    /\bdata-component-role="/gi,
  );
  const ornamentCount = countMatches(
    html,
    /<hr\b/gi,
  );
  const templateRoots = countMatches(
    html,
    /\bclass="[^"]*\b(?:xy-littleh-page|xy-fused-page)\b|\bdata-fusion-v2-page\b/gi,
  );
  return {
    chars: codePointLength(text),
    headings: headings.length,
    h1Count: headings.filter((level) => level === 1).length,
    paragraphs: paragraphs.length,
    averageParagraphChars: paragraphLengths.length
      ? paragraphLengths.reduce((sum, value) => sum + value, 0) /
        paragraphLengths.length
      : 0,
    longestParagraphChars: paragraphLengths.length
      ? Math.max(...paragraphLengths)
      : 0,
    mediaCount,
    galleryCount,
    componentCount,
    ornamentCount,
    templateRoots,
    attachmentIds: extractAttachmentIds(html),
  };
}

export function evaluateLayout(
  beforeInput,
  afterInput,
  options = {},
) {
  const before = layoutMetrics(beforeInput);
  const after = layoutMetrics(afterInput);
  const allowRemoveTemplate = options.allowRemoveTemplate === true;
  const beforeIds = new Set(before.attachmentIds);
  const afterIds = new Set(after.attachmentIds);
  const missingAttachments = before.attachmentIds.filter(
    (id) => !afterIds.has(id),
  );
  const retention = before.chars > 0
    ? after.chars / before.chars
    : 1;

  let fidelity = 100;
  fidelity -= Math.min(70, missingAttachments.length * 35);
  if (after.mediaCount < before.mediaCount) fidelity -= 20;
  if (before.chars >= 20) {
    if (retention < 0.72) fidelity -= 50;
    else if (retention < 0.9) fidelity -= 12;
  }
  if (
    before.templateRoots > 0 &&
    after.templateRoots === 0 &&
    !allowRemoveTemplate
  ) {
    fidelity -= 35;
  }
  fidelity = clamp(fidelity);

  let hierarchy = 82;
  if (after.headings === 0) {
    hierarchy += after.chars < 260 ? 4 : -8;
  }
  if (after.h1Count === 1) hierarchy += 10;
  else if (after.h1Count > 1) hierarchy -= (after.h1Count - 1) * 18;
  if (after.headings >= 2 && after.headings <= 10) hierarchy += 6;
  if (after.headings > 12) {
    hierarchy -= Math.min(22, (after.headings - 12) * 3);
  }
  if (after.chars < 260 && after.headings > 3) {
    hierarchy -= Math.min(16, (after.headings - 3) * 4);
  }
  hierarchy = clamp(hierarchy);

  let density = 85;
  if (after.paragraphs > 0) {
    if (after.averageParagraphChars >= 25 && after.averageParagraphChars <= 120) {
      density += 8;
    }
    if (after.averageParagraphChars > 180) density -= 18;
    else if (after.averageParagraphChars > 130) density -= 8;
    if (after.longestParagraphChars > 260) density -= 14;
    else if (after.longestParagraphChars > 180) density -= 6;
    if (after.averageParagraphChars < 8 && after.chars > 40) density -= 6;
  } else if (after.chars > 80 && after.headings === 0) {
    density -= 12;
  }
  density = clamp(density);

  let media = 86;
  if (after.mediaCount === 0) {
    media = before.mediaCount > 0 ? 40 : 88;
  } else {
    media = 84;
    if (after.galleryCount > 0) media += 8;
    if (after.mediaCount >= 3 && after.galleryCount === 0) media -= 14;
    media += Math.min(6, after.mediaCount * 2);
  }
  media = clamp(media);

  const budget =
    after.chars < 260 ? 2 : after.chars < 1200 ? 6 : 12;
  const accentCount =
    after.componentCount + after.ornamentCount + after.templateRoots;
  const polishRuleCount = options.nextPolishRules
    ? Object.keys(options.nextPolishRules).length
    : countMatches(afterInput, /\bdata-polish-id="/gi);
  let restraint = 100;
  if (accentCount > budget) {
    restraint -= Math.min(60, (accentCount - budget) * 10);
  }
  if (polishRuleCount > 16) {
    restraint -= Math.min(20, (polishRuleCount - 16) * 2);
  }
  restraint = clamp(restraint);

  let score = clamp(
    fidelity * 0.35 +
      hierarchy * 0.2 +
      density * 0.2 +
      media * 0.1 +
      restraint * 0.15,
  );

  const issues = [];
  if (missingAttachments.length || after.mediaCount < before.mediaCount) {
    issues.push(
      issue(
        "media_missing",
        "blocker",
        missingAttachments.length
          ? `Layout would remove media: ${missingAttachments.join(", ")}.`
          : "Layout would remove an image or video.",
        missingAttachments,
      ),
    );
  }
  if (
    before.templateRoots > 0 &&
    after.templateRoots === 0 &&
    !allowRemoveTemplate
  ) {
    issues.push(
      issue(
        "template_lost",
        "blocker",
        "Layout would remove the existing page template.",
      ),
    );
  }
  if (before.chars >= 20 && retention < 0.72) {
    issues.push(
      issue(
        "layout_text_loss",
        "blocker",
        "Layout would remove too much visible text.",
      ),
    );
  }
  if (accentCount > budget) {
    issues.push(
      issue(
        "decorative_overload",
        "warning",
        "Too many decorative blocks compete with the writing.",
        accentCount,
      ),
    );
  }
  if (accentCount > budget * 2 + 2) {
    issues.push(
      issue(
        "layout_overstructured",
        "blocker",
        "The post is too short for this much decoration.",
        accentCount,
      ),
    );
  }
  if (
    after.averageParagraphChars > 130 ||
    after.longestParagraphChars > 180
  ) {
    issues.push(
      issue(
        "dense_paragraph",
        "warning",
        "A paragraph is dense enough to slow phone reading.",
      ),
    );
  }
  if (
    after.h1Count > 1 ||
    (after.chars < 260 && after.headings > 3) ||
    after.headings > 12
  ) {
    issues.push(
      issue(
        "heading_hierarchy",
        "warning",
        "Heading levels are too many or repeated for this post.",
      ),
    );
  }
  if (after.mediaCount >= 3 && after.galleryCount === 0) {
    issues.push(
      issue(
        "media_without_gallery",
        "warning",
        "Three or more media items should use a grouped layout.",
      ),
    );
  }
  if (polishRuleCount > 16) {
    issues.push(
      issue(
        "many_style_overrides",
        "warning",
        "Many separate style overrides make the page harder to maintain.",
        polishRuleCount,
      ),
    );
  }
  if (
    before.chars >= 20 &&
    retention >= 0.72 &&
    retention < 0.9
  ) {
    issues.push(
      issue(
        "text_thinned",
        "warning",
        "Layout keeps only part of the visible text.",
      ),
    );
  }
  const gate = gateFromIssues(issues);
  if (!gate.ready) score = Math.min(score, 50);

  return {
    score,
    grade: gradeFromScore(score),
    dimensions: {
      fidelity,
      hierarchy,
      density,
      media,
      restraint,
    },
    issues,
    gate,
    metrics: {
      beforeChars: before.chars,
      afterChars: after.chars,
      textRetention: Number(retention.toFixed(2)),
      headings: after.headings,
      h1Count: after.h1Count,
      paragraphs: after.paragraphs,
      mediaCount: after.mediaCount,
      galleryCount: after.galleryCount,
      accentCount,
      accentBudget: budget,
      attachmentIds: after.attachmentIds,
    },
  };
}

export function evaluateEditorialQuality({
  beforeHtml = "",
  afterHtml = "",
  rewriteBeforeHtml = beforeHtml,
  rewriteAfterHtml = afterHtml,
  changedText = false,
  allowFactChanges = false,
  allowUnchangedReadableText = false,
  allowRemoveTemplate = false,
  nextPolishRules = null,
} = {}) {
  const rewrite = changedText
    ? evaluateTextRewrite(
        readableText(rewriteBeforeHtml),
        readableText(rewriteAfterHtml),
        { allowFactChanges, allowUnchangedReadableText },
      )
    : null;
  const layout = evaluateLayout(beforeHtml, afterHtml, {
    allowRemoveTemplate,
    nextPolishRules,
  });
  const issues = [];
  if (rewrite) issues.push(...rewrite.issues);
  if (layout) issues.push(...layout.issues);
  const gate = gateFromIssues(issues);
  let score = rewrite
    ? clamp(rewrite.score * 0.65 + layout.score * 0.35)
    : layout.score;
  if (!gate.ready) score = Math.min(score, 50);
  return {
    version: 1,
    score,
    grade: gradeFromScore(score),
    rewrite,
    layout,
    issues,
    gate,
  };
}

export function qualitySummary(quality) {
  if (!quality) return "";
  const parts = [`Quality ${quality.score}`];
  if (quality.rewrite) parts.push(`Polish ${quality.rewrite.score}`);
  if (quality.layout) parts.push(`Layout ${quality.layout.score}`);
  const notes = Array.from(
    new Set(
      (quality.issues || [])
        .filter((item) => item.severity !== "blocker")
        .map((item) => item.code),
    ),
  ).length;
  if (notes) parts.push(`${notes} ${notes === 1 ? "note" : "notes"}`);
  return parts.join(" · ");
}
