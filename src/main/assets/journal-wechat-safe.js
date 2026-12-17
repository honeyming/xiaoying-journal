/*
 * WeChat-safe palette and layout guidance derived from WXLayoutSkill.
 * Source: https://github.com/TanShilongMario/WXLayoutSkill
 * License: MIT (see WXLAYOUT-LICENSE.txt)
 */
(function(root) {
  "use strict";

  var FAMILIES = {
    parchment: {
      label: "羊皮纸",
      base: "#F4ECD7",
      border: "#D9CEB0",
      scale: {
        "50": "#FAF6EC",
        "100": "#F4ECD7",
        "200": "#EDE4CF",
        "300": "#E5D9BC",
        "400": "#D9CEB0",
        "500": "#D4C4A8",
      },
    },
    rose: {
      label: "尘粉",
      base: "#CFB7B7",
      border: "#B8A0A0",
      scale: {
        "50": "#F0E4E4",
        "100": "#E8D5D5",
        "200": "#CFB7B7",
        "300": "#D9C4C4",
        "400": "#B8A0A0",
        "500": "#A89090",
      },
    },
    sage: {
      label: "鼠尾草",
      base: "#BAC895",
      border: "#9FA882",
      scale: {
        "50": "#E8EDD8",
        "100": "#D4DEB8",
        "200": "#BAC895",
        "300": "#C5D0A8",
        "400": "#9FA882",
        "500": "#8A9470",
      },
    },
    lavender: {
      label: "薰衣草",
      base: "#C8C0D4",
      border: "#B0A8C4",
      scale: {
        "50": "#E4DFEC",
        "100": "#D8D2E4",
        "200": "#C8C0D4",
        "300": "#B8B0C8",
        "400": "#B0A8C4",
        "500": "#9890AD",
      },
    },
    warmNeutral: {
      label: "暖灰",
      base: "#E8E4DE",
      border: "#D1D1D6",
      scale: {
        "50": "#F0EEEA",
        "100": "#E8E4DE",
        "200": "#D8D4CC",
        "300": "#5C5348",
        "400": "#44403C",
      },
    },
    charcoal: {
      label: "炭灰",
      base: "#383838",
      border: "#555555",
      scale: {
        "100": "#525252",
        "200": "#444444",
        "300": "#383838",
        "400": "#2D2D2D",
        "500": "#161618",
      },
    },
    neutral: {
      label: "中性灰",
      surface: "#FAFAFA",
      surfaceGray: "#EEEEEE",
      border: "#D1D1D6",
      textPrimary: "#383838",
      textSecondary: "#666666",
    },
    bridge: {
      label: "过渡",
      base: "#DFD5C8",
      border: "#D4C4A8",
      parchmentRose: "#DFD5C8",
      roseSage: "#D4C9AE",
      sageParchment: "#D8DFC8",
      morandiBlueParchment: "#C8D4DC",
    },
    morandiBlue: {
      label: "莫兰迪蓝",
      base: "#B8C4CC",
      border: "#8A9AA8",
      scale: {
        "50": "#EEF1F4",
        "100": "#D4DCE3",
        "200": "#B8C4CC",
        "300": "#A8B8C4",
        "400": "#8A9AA8",
        "500": "#738291",
      },
      scaleDark: {
        "100": "#6B7B8A",
        "200": "#526872",
        "300": "#3D4F5C",
        "400": "#2F3E48",
        "500": "#243038",
      },
    },
  };

  var TEXT_SCHEMES = {
    onLightNeutral: ["#383838", "#525252", "#666666", "#888888"],
    onLightBlueGray: ["#2F3840", "#4A5258", "#5C6570", "#7A8490"],
    onDarkWarm: ["#F4ECD7", "#EDE4CF", "#D4DCE3", "#B8C4CC"],
    onDarkCool: ["#F0F2F4", "#D4DCE3", "#A8B8C4", "#8A9AA8"],
  };

  var HIGHLIGHTS = {
    warm: {
      id: "H1",
      label: "暖琥珀",
      base: "#B8A078",
      deep: "#6E6248",
      border: "#9A8868",
      tint: "#F0E8D8",
      onLight: "#6E6248",
      onDark: "#E5D9BC",
    },
    cool: {
      id: "H2",
      label: "板岩青",
      base: "#8AADA4",
      deep: "#4A635C",
      border: "#6B8A82",
      tint: "#E4EDEA",
      onLight: "#4A635C",
      onDark: "#A8C4BC",
    },
  };

  var THEMES = {
    warm: {
      label: "暖中性",
      surface: "#FAFAFA",
      soft: "#F4ECD7",
      heading: "#383838",
      body: "#525252",
      muted: "#666666",
      border: "#D9CEB0",
      accent: "#6E6248",
      highlight: "warm",
      textScheme: "onLightNeutral",
    },
    "warm-mixed": {
      label: "暖混合",
      surface: "#EEEEEE",
      soft: "#F4ECD7",
      heading: "#383838",
      body: "#525252",
      muted: "#666666",
      border: "#D9CEB0",
      accent: "#6E6248",
      highlight: "warm",
      textScheme: "onLightNeutral",
    },
    "cool-neutral": {
      label: "冷中性",
      surface: "#FAFAFA",
      soft: "#EEF1F4",
      heading: "#2F3840",
      body: "#4A5258",
      muted: "#5C6570",
      border: "#B8C4CC",
      accent: "#4A635C",
      highlight: "cool",
      textScheme: "onLightBlueGray",
    },
    "morandi-soft": {
      label: "莫兰迪柔色",
      surface: "#EEF1F4",
      soft: "#D4DCE3",
      heading: "#2F3840",
      body: "#4A5258",
      muted: "#5C6570",
      border: "#8A9AA8",
      accent: "#4A635C",
      highlight: "cool",
      textScheme: "onLightBlueGray",
    },
    "neutral-warm-accent": {
      label: "中性暖点缀",
      surface: "#FAFAFA",
      soft: "#EEEEEE",
      heading: "#383838",
      body: "#525252",
      muted: "#666666",
      border: "#D1D1D6",
      accent: "#6E6248",
      highlight: "warm",
      textScheme: "onLightNeutral",
    },
    "dark-accent": {
      label: "深底暖点缀",
      dark: true,
      surface: "#383838",
      soft: "#2D2D2D",
      heading: "#F4ECD7",
      body: "#EDE4CF",
      muted: "#D4DCE3",
      border: "#555555",
      accent: "#E5D9BC",
      highlight: "warm",
      textScheme: "onDarkWarm",
    },
  };

  var TEMPLATES = {
    T00: {
      label: "开篇杂志",
      useWhen: "always at the opening",
    },
    T01: {
      label: "笔记",
      useWhen: "personal reflection, memory or a quiet diary passage",
    },
    T02: {
      label: "山水理念",
      useWhen: "layered ideas or a calm East-Asian interlude; use at most once",
    },
    T03: {
      label: "对比路径",
      useWhen: "parallel options, paths or before-after comparison",
    },
    T04: {
      label: "架构极客",
      useWhen: "a technical process genuinely needs layers or data flow",
    },
    T05: {
      label: "故事",
      useWhen: "a narrative scene with media or a turning point",
    },
    T06: {
      label: "元测试深块",
      useWhen: "a checklist, inventory or self-test",
    },
    T07: {
      label: "路线图",
      useWhen: "a journey, chronology, stages or plan",
    },
    T08: {
      label: "结语",
      useWhen: "the closing reflection or final takeaway",
    },
    T99: {
      label: "页脚灰栏",
      useWhen: "an optional compact source or date footer",
    },
    L01: {
      label: "中性长文卡",
      useWhen: "the first half of a long-form article",
    },
    L02: {
      label: "羊皮纸长文卡",
      useWhen: "the closing half of a long-form article",
    },
  };

  var TEMPLATE_STATUS = {
    T00: "validated",
    T01: "validated",
    T02: "validated",
    T03: "validated",
    T04: "validated",
    T05: "pending-safe-migration",
    T06: "validated",
    T07: "validated",
    T08: "validated",
    T99: "validated",
    L01: "validated",
    L02: "validated",
  };

  var RULES = [
    "Use only the resolved palette roles in this guide for WeChat-safe light and dark readability.",
    "Keep to two or three card types; do not turn every section into a card.",
    "Use at most two dark cards and never place them consecutively.",
    "Use highlight colors only for short strong spans, tags and thin borders.",
    "Avoid gradients, pure #FFFFFF surfaces, rgba shadows and unsupported image grids.",
    "Choose T05 only for story-shaped content until its safe palette migration is validated.",
    "Preserve every sentence and attachment; this guide never adds demo text.",
  ];

  var FORBIDDEN_TAGS = [
    "div",
    "style",
    "script",
    "iframe",
    "form",
    "input",
    "button",
    "canvas",
  ];
  var VOID_TAGS = [
    "img",
    "br",
    "hr",
    "input",
    "meta",
    "link",
    "source",
    "wbr",
  ];

  function clean(value) {
    return String(value || "").replace(/\s+/g, " ").trim();
  }

  function plainText(value) {
    return clean(
      String(value || "")
        .replace(/<style\b[\s\S]*?<\/style>/gi, " ")
        .replace(/<script\b[\s\S]*?<\/script>/gi, " ")
        .replace(/<[^>]+>/g, " ")
        .replace(/&nbsp;/gi, " ")
        .replace(/&amp;/gi, "&")
    );
  }

  function count(value, pattern) {
    return (String(value || "").match(pattern) || []).length;
  }

  function families() {
    return Object.keys(FAMILIES);
  }

  function token(path) {
    var parts = String(path || "").split(".");
    var head = parts[0];
    if (head === "textScheme") {
      var schemeKey = String(parts[1] || "");
      var match = /^(.*)L([1-4])$/.exec(schemeKey);
      var values = TEXT_SCHEMES[match ? match[1] : schemeKey];
      if (!values) return "";
      return match ? values[Number(match[2]) - 1] : values.slice();
    }
    if (head === "highlights") {
      var highlight = HIGHLIGHTS[parts[1]];
      return highlight ? highlight[parts[2]] || "" : "";
    }
    var family = FAMILIES[head];
    if (!family) return "";
    var key = parts[1];
    if (key === "scale" || key === "scaleDark") {
      return family[key] && family[key][parts[2]] || "";
    }
    return family[key] || "";
  }

  function theme(id) {
    var value = THEMES[String(id || "")] || THEMES.warm;
    var highlightKey = value.highlight || "warm";
    var schemeId = value.textScheme || "onLightNeutral";
    var highlight = HIGHLIGHTS[highlightKey];
    return {
      id: String(id || "warm"),
      label: value.label,
      dark: Boolean(value.dark),
      colors: {
        surface: value.surface,
        soft: value.soft,
        heading: value.heading,
        body: value.body,
        muted: value.muted,
        border: value.border,
        accent: value.accent,
      },
      highlight: {
        id: highlight.id,
        label: highlight.label,
        base: highlight.base,
        deep: highlight.deep,
        border: highlight.border,
        tint: highlight.tint,
        onLight: highlight.onLight,
        onDark: highlight.onDark,
      },
      textScheme: {
        id: schemeId,
        levels: (TEXT_SCHEMES[schemeId] || TEXT_SCHEMES.onLightNeutral).slice(),
      },
    };
  }

  function analyzeHtml(value) {
    var source = String(value || "");
    var text = plainText(source);
    return {
      chars: text.length,
      headings: count(source, /<h[1-3]\b/gi),
      media: count(source, /<(?:img|video|figure)\b/gi),
      quotes: count(source, /<blockquote\b/gi),
      route: /路线|途经|出发|回程|公里|km|到达|前往|骑往|沿着|穿过/i.test(text),
      chronology: /\b\d{1,2}[:：]\d{2}\b|上午|中午|下午|傍晚|晚上|第[一二三四五六七八九十]+天/.test(text),
      reflection: /觉得|想起|明白|后来|如果|希望|记得|舍不得|最想/.test(text),
    };
  }

  function normalizeMetrics(source) {
    var metrics = source && typeof source === "object"
      ? source
      : analyzeHtml(source);
    return {
      chars: Math.max(0, Number(metrics.chars) || 0),
      headings: Math.max(0, Number(metrics.headings) || 0),
      media: Math.max(0, Number(metrics.media) || 0),
      quotes: Boolean(metrics.quotes),
      route: Boolean(metrics.route),
      chronology: Boolean(metrics.chronology),
      reflection: Boolean(metrics.reflection),
    };
  }

  function recommend(metrics, profileId) {
    var themeId = "warm";
    if (profileId === "roadbook") themeId = "cool-neutral";
    else if (profileId === "travel-story") themeId = "neutral-warm-accent";

    var ids = [];
    var reason = "";
    if (metrics.chars >= 3200) {
      ids = ["L01", "L02"];
      reason = "long-form reading uses paired long cards instead of repeated section cards";
    } else {
      var middle = metrics.route || metrics.chronology
        ? "T07"
        : metrics.media >= 2 || metrics.quotes
          ? "T05"
          : "T01";
      ids = ["T00", middle, "T08"];
      reason = metrics.route || metrics.chronology
        ? "route and chronology benefit from the timeline card"
        : metrics.media >= 2 || metrics.quotes
          ? "scenes and quotations benefit from one story card"
          : "a compact opening, one diary card and a closing stay restrained";
    }
    return {
      themeId: themeId,
      templateIds: ids,
      reason: reason,
    };
  }

  function pushIssue(list, code, value) {
    if (value > 0) list.push({ code: code, count: value });
  }

  function audit(html) {
    var input = String(html || "");
    var errors = [];
    var warnings = [];
    FORBIDDEN_TAGS.forEach(function(tag) {
      pushIssue(
        errors,
        "wechat-" + tag,
        count(input, new RegExp("<\\/?" + tag + "\\b", "gi"))
      );
    });
    pushIssue(errors, "wechat-class", count(input, /\sclass\s*=/gi));
    pushIssue(errors, "wechat-id", count(input, /\sid\s*=/gi));
    pushIssue(
      warnings,
      "wechat-gradient",
      count(input, /(?:linear|radial)-gradient\s*\(/gi)
    );
    pushIssue(
      warnings,
      "wechat-image-reupload",
      count(input, /\bsrc\s*=\s*["']data:image\//gi)
    );

    var tokenPattern =
      /<!--[\s\S]*?-->|<\/?([a-zA-Z][\w:-]*)(?:\s+(?:"[^"]*"|'[^']*'|[^'">])*)?\s*\/?>|([^<]+)/g;
    var stack = [];
    var skipDepth = 0;
    var leaf = 0;
    var unwrapped = 0;
    var match;
    while ((match = tokenPattern.exec(input))) {
      if (!match[1] && !match[2]) continue;
      if (match[2] !== undefined) {
        if (
          skipDepth === 0 &&
          clean(match[2]) &&
          !stack.some(function(item) { return item.leaf; })
        ) {
          unwrapped += 1;
        }
        continue;
      }
      var raw = match[0];
      var name = String(match[1] || "").toLowerCase();
      var closing = raw[1] === "/";
      var selfClosing = /\/\s*>$/.test(raw) || VOID_TAGS.indexOf(name) >= 0;
      if (name === "style" || name === "script") {
        if (closing) skipDepth = Math.max(0, skipDepth - 1);
        else if (!selfClosing) skipDepth += 1;
        continue;
      }
      if (closing) {
        for (var index = stack.length - 1; index >= 0; index -= 1) {
          if (stack[index].name === name) {
            stack.splice(index, 1);
            break;
          }
        }
      } else if (!selfClosing) {
        var isLeaf =
          name === "span" &&
          /\sleaf(?:\s*=|\s|>)/i.test(raw);
        if (isLeaf) leaf += 1;
        stack.push({ name: name, leaf: isLeaf });
      }
    }
    pushIssue(errors, "wechat-unwrapped-text", unwrapped);
    return {
      ok: errors.length === 0,
      errors: errors,
      warnings: warnings,
      counts: {
        leaf: leaf,
        inlineStyles: count(input, /\sstyle\s*=/gi),
      },
    };
  }

  function guide(source, profileId) {
    var metrics = normalizeMetrics(source);
    var recommendation = recommend(metrics, String(profileId || ""));
    var resolvedTheme = theme(recommendation.themeId);
    return {
      version: 1,
      source: "WXLayoutSkill (MIT)",
      profileId: String(profileId || ""),
      theme: resolvedTheme,
      templates: recommendation.templateIds.map(function(id) {
        return {
          id: id,
          label: TEMPLATES[id].label,
          useWhen: TEMPLATES[id].useWhen,
          status: TEMPLATE_STATUS[id],
        };
      }),
      textScheme: resolvedTheme.textScheme,
      reason: recommendation.reason,
      rules: RULES.slice(),
      audit: typeof source === "string" ? audit(source) : null,
    };
  }

  root.XiaoyingWechatSafe = {
    version: 1,
    families: families,
    token: token,
    theme: theme,
    templates: function() {
      return Object.keys(TEMPLATES).map(function(id) {
        return {
          id: id,
          label: TEMPLATES[id].label,
          useWhen: TEMPLATES[id].useWhen,
          status: TEMPLATE_STATUS[id],
        };
      });
    },
    recommend: function(source, profileId) {
      return recommend(normalizeMetrics(source), String(profileId || ""));
    },
    guide: guide,
    audit: audit,
  };
})(typeof window !== "undefined" ? window : globalThis);
