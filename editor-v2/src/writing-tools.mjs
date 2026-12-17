export const WRITING_TEMPLATES = Object.freeze([
  {
    id: "daily",
    title: "Daily",
    hint: "What mattered today",
    category: "Journal",
    suggestedAt: ["morning", "afternoon", "evening", "night"],
    body:
      "# Today\n\n" +
      "## What happened\n\n\n" +
      "## What stayed with me\n\n\n" +
      "## One thing for tomorrow\n\n",
  },
  {
    id: "moment",
    title: "Moment",
    hint: "Keep one moment",
    category: "Capture",
    suggestedAt: ["afternoon", "evening"],
    body:
      "# A moment to remember\n\n" +
      "**What I saw**\n\n\n" +
      "**What I felt**\n\n\n" +
      "**What I want to keep**\n\n",
  },
  {
    id: "ride",
    title: "Ride / trip",
    hint: "Route, places and feeling",
    category: "Travel",
    suggestedAt: ["morning", "afternoon", "evening"],
    body:
      "# Ride / trip\n\n" +
      "**Route**\n\n\n" +
      "**Places along the way**\n\n\n" +
      "**What the ride felt like**\n\n\n" +
      "**One thing to remember**\n\n",
  },
  {
    id: "gratitude",
    title: "Gratitude",
    hint: "Three good things",
    category: "Reflection",
    suggestedAt: ["evening", "night"],
    body:
      "# Three things I am grateful for\n\n" +
      "1. First good thing\n" +
      "2. Second good thing\n" +
      "3. Third good thing\n\n" +
      "## One thing I want to remember\n\n",
  },
  {
    id: "weekly",
    title: "Weekly",
    hint: "Look back gently",
    category: "Review",
    suggestedAt: ["evening", "night"],
    body:
      "# This week\n\n" +
      "## What mattered\n\n\n" +
      "## What felt difficult\n\n\n" +
      "## What I want to carry forward\n\n",
  },
  {
    id: "morning",
    title: "Morning",
    hint: "Set a gentle direction",
    category: "Journal",
    suggestedAt: ["morning"],
    body:
      "# Morning\n\n" +
      "**One thing that matters today**\n\n\n" +
      "**What I am looking forward to**\n\n\n" +
      "**A note to myself**\n\n",
  },
  {
    id: "evening",
    title: "Evening",
    hint: "Close the day softly",
    category: "Review",
    suggestedAt: ["evening", "night"],
    body:
      "# Evening\n\n" +
      "**What went well**\n\n\n" +
      "**What can be lighter tomorrow**\n\n\n" +
      "**Before I sleep**\n\n",
  },
  {
    id: "health",
    title: "Health",
    hint: "Notice and follow up",
    category: "Care",
    suggestedAt: ["morning", "night"],
    body:
      "# How I feel\n\n" +
      "**What I noticed**\n\n\n" +
      "**What I decided**\n\n\n" +
      "**Follow-up**\n\n",
  },
]);

export const SYMBOL_GROUPS = Object.freeze([
  Object.freeze({
    id: "punctuation",
    label: "Punctuation",
    items: Object.freeze([
      { id: "em-dash", label: "Em dash", value: "—" },
      { id: "en-dash", label: "En dash", value: "–" },
      { id: "ellipsis", label: "Ellipsis", value: "…" },
      { id: "middle-dot", label: "Middle dot", value: "·" },
      { id: "bullet", label: "Bullet", value: "•" },
      { id: "section", label: "Section", value: "§" },
      { id: "paragraph", label: "Paragraph", value: "¶" },
      { id: "number", label: "Number", value: "№" },
    ]),
  }),
  Object.freeze({
    id: "marks",
    label: "Marks",
    items: Object.freeze([
      { id: "check", label: "Check", value: "✓" },
      { id: "cross", label: "Cross", value: "×" },
      { id: "star", label: "Star", value: "★" },
      { id: "star-outline", label: "Star outline", value: "☆" },
      { id: "heart", label: "Heart", value: "♥" },
      { id: "heart-outline", label: "Heart outline", value: "♡" },
      { id: "degree", label: "Degree", value: "°" },
      { id: "plus-minus", label: "Plus minus", value: "±" },
    ]),
  }),
  Object.freeze({
    id: "arrows",
    label: "Arrows",
    items: Object.freeze([
      { id: "right-arrow", label: "Right arrow", value: "→" },
      { id: "left-arrow", label: "Left arrow", value: "←" },
      { id: "up-arrow", label: "Up arrow", value: "↑" },
      { id: "down-arrow", label: "Down arrow", value: "↓" },
      { id: "both-arrows", label: "Both arrows", value: "↔" },
      { id: "return-arrow", label: "Return arrow", value: "↵" },
      { id: "less-equal", label: "Less or equal", value: "≤" },
      { id: "greater-equal", label: "Greater or equal", value: "≥" },
    ]),
  }),
  Object.freeze({
    id: "pairs",
    label: "Pairs",
    items: Object.freeze([
      {
        id: "cjk-double-quote",
        label: "Double quotes",
        open: "“",
        close: "”",
      },
      {
        id: "cjk-corner-quote",
        label: "Corner quotes",
        open: "「",
        close: "」",
      },
      {
        id: "double-corner-quote",
        label: "Double corner quotes",
        open: "『",
        close: "』",
      },
      { id: "book-title", label: "Book title", open: "《", close: "》" },
      { id: "angle-brackets", label: "Angle brackets", open: "〈", close: "〉" },
      { id: "lenticular", label: "Lenticular brackets", open: "【", close: "】" },
      { id: "parentheses", label: "Parentheses", open: "（", close: "）" },
      { id: "square-brackets", label: "Square brackets", open: "[", close: "]" },
    ]),
  }),
]);

export const COMMON_SYMBOLS = Object.freeze(
  SYMBOL_GROUPS.flatMap((group) =>
    group.items.map((item) => Object.freeze({ ...item, group: group.id }))
  ),
);

const TIME_PERIODS = Object.freeze({
  morning: Object.freeze(["morning", "daily", "ride", "moment", "health"]),
  afternoon: Object.freeze(["moment", "ride", "daily", "health", "weekly"]),
  evening: Object.freeze(["evening", "daily", "gratitude", "ride", "weekly"]),
  night: Object.freeze(["daily", "gratitude", "health", "evening", "weekly"]),
});

export function writingPeriodForHour(hour) {
  const value = Number(hour);
  if (value >= 5 && value < 12) return "morning";
  if (value >= 12 && value < 18) return "afternoon";
  if (value >= 18 && value < 23) return "evening";
  return "night";
}

export function suggestWritingTemplates(hour, recentIds = [], limit = 5) {
  const templates = new Map(WRITING_TEMPLATES.map((item) => [item.id, item]));
  const orderedIds = [
    ...recentIds,
    ...(TIME_PERIODS[writingPeriodForHour(hour)] || []),
    ...WRITING_TEMPLATES.map((item) => item.id),
  ];
  const seen = new Set();
  const result = [];
  for (const id of orderedIds) {
    const template = templates.get(String(id || ""));
    if (!template || seen.has(template.id)) continue;
    seen.add(template.id);
    result.push(template);
    if (result.length >= Math.max(1, Number(limit) || 5)) break;
  }
  return result;
}

export function matchesWritingCommand(command, query) {
  const needle = String(query || "").trim().toLowerCase();
  if (!needle) return true;
  const fields = [
    command.label,
    command.hint,
    ...(Array.isArray(command.keywords) ? command.keywords : []),
  ];
  return fields.some((value) =>
    String(value || "").toLowerCase().includes(needle)
  );
}

export function filterWritingCommands(commands, query) {
  return (Array.isArray(commands) ? commands : [])
    .filter((command) => matchesWritingCommand(command, query));
}
