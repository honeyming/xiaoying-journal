(function (root) {
  "use strict";

  var GROUP_ALIASES = {
    appearance: [
      "外观", "主题", "字体", "字号", "行距", "段距", "段落间距", "排版",
      "卡片", "图片", "深浅", "accent", "theme", "font", "font size",
      "line height", "paragraph", "card", "density", "image", "dark", "light",
      "waiguan", "wg", "ziti", "zt",
    ],
    privacy: [
      "隐私", "后台", "隐藏", "截屏", "hide", "background", "screenshot",
      "yin si", "ys", "houtai", "ht", "jietu", "jt",
    ],
    "app lock": [
      "应用锁", "锁", "密码", "通行码", "lock", "passcode", "pin",
      "yingyongsuo", "yys", "suo", "mima", "mm",
    ],
    "devices sync": [
      "设备", "同步", "配对", "局域网", "device", "pair", "peer", "sync",
      "lan", "shebei", "sb", "tongbu", "tb", "peidui", "pd",
    ],
    "mcp access": [
      "mcp", "智能体", "令牌", "客户端", "工具", "token", "client", "server",
      "zhinengti", "znt", "lingpai", "lp", "kehu", "kh",
    ],
    "windows sync optional": [
      "windows", "桌面", "同步", "tailscale", "server", "address", "connection",
      "zhuomian", "zm", "tongbu", "tb", "dizhi", "dz",
    ],
    "phone ai": [
      "ai", "模型", "模型配置", "gemini", "nano", "deepseek", "api key",
      "provider", "model", "llm", "moxing", "mx", "peizhi", "pz",
    ],
    maps: [
      "地图", "高德", "amap", "map", "location", "key", "ditu", "dt", "gaode",
      "gd",
    ],
    "data backup": [
      "数据", "备份", "恢复", "导入", "导出", "存储", "清理", "回收站",
      "backup", "restore", "import", "export", "storage", "recycle", "repair",
      "shuju", "sj", "beifen", "bf", "huifu", "hf", "daoru", "dr", "daochu",
      "dc", "cunchu", "cc", "huishouzhan", "hsz",
    ],
    "home tools": [
      "首页工具", "工具栏", "工具", "入口", "隐藏", "home", "toolbar",
      "tools", "buttons", "mood", "ying", "search", "media", "calendar",
      "capture", "map", "shouye", "sy", "gongju", "gj", "rukou", "rk",
    ],
    about: [
      "关于", "版本", "更新", "about", "version", "update", "release", "github",
      "guanyu", "gy", "banben", "bb", "gengxin", "gx",
    ],
  };

  function normalize(value) {
    return String(value == null ? "" : value)
      .normalize("NFKC")
      .toLowerCase()
      .replace(/[&·•_\-]+/g, " ")
      .replace(/\s+/g, " ")
      .trim();
  }

  function compact(value) {
    return normalize(value).replace(/\s+/g, "");
  }

  function splitTerms(query) {
    var normalized = normalize(query);
    return normalized ? normalized.split(" ").filter(Boolean) : [];
  }

  function aliasesFor(groupTitle) {
    var key = compact(groupTitle);
    var names = Object.keys(GROUP_ALIASES);
    for (var index = 0; index < names.length; index += 1) {
      if (compact(names[index]) === key) {
        return GROUP_ALIASES[names[index]].slice();
      }
    }
    return [];
  }

  function joinKeywords(keywords) {
    if (Array.isArray(keywords)) return keywords.join(" ");
    return String(keywords || "");
  }

  function fieldScore(value, term) {
    var text = normalize(value);
    var packed = compact(value);
    var needle = normalize(term);
    var packedNeedle = compact(term);
    if (!needle || !text) return 0;
    if (text === needle || packed === packedNeedle) return 1000;
    if (text.indexOf(needle) === 0 || packed.indexOf(packedNeedle) === 0) {
      return 760;
    }
    if (text.indexOf(needle) >= 0 || packed.indexOf(packedNeedle) >= 0) {
      return 580;
    }
    return 0;
  }

  function matchScore(value, term, maximum) {
    var text = normalize(value);
    var packed = compact(value);
    var needle = normalize(term);
    var packedNeedle = compact(term);
    if (!needle || !text) return 0;
    if (text.indexOf(needle) >= 0 || packed.indexOf(packedNeedle) >= 0) {
      return maximum;
    }
    return 0;
  }

  function evaluate(entry, terms) {
    if (!entry || !terms.length) return null;
    var title = String(entry.title || "");
    var breadcrumb = String(entry.breadcrumb || "");
    var keywords = joinKeywords(entry.keywords);
    var total = 0;
    var matchedTerms = [];
    for (var index = 0; index < terms.length; index += 1) {
      var term = terms[index];
      var score = Math.max(
        fieldScore(title, term),
        matchScore(breadcrumb, term, 320),
        matchScore(keywords, term, entry.topLevel ? 180 : 260),
      );
      if (!score) return null;
      total += score;
      matchedTerms.push(term);
    }
    if (terms.length > 1) {
      var whole = terms.join(" ");
      if (normalize(title) === whole || compact(title) === compact(whole)) {
        total += 300;
      } else if (
        normalize(title).indexOf(whole) >= 0 ||
        compact(title).indexOf(compact(whole)) >= 0
      ) {
        total += 120;
      }
    }
    if (entry.topLevel) total += 35;
    return {
      entry: entry,
      score: total,
      matchedTerms: matchedTerms,
    };
  }

  function search(entries, query) {
    var terms = splitTerms(query);
    if (!entries || !terms.length) return [];
    var matches = [];
    for (var index = 0; index < entries.length; index += 1) {
      var matched = evaluate(entries[index], terms);
      if (matched) {
        matched.order = index;
        matches.push(matched);
      }
    }
    matches.sort(function (left, right) {
      if (right.score !== left.score) return right.score - left.score;
      return left.order - right.order;
    });
    return matches;
  }

  root.XiaoyingSettingsSearch = {
    aliasesFor: aliasesFor,
    compact: compact,
    normalize: normalize,
    search: search,
    splitTerms: splitTerms,
  };
})(typeof window !== "undefined" ? window : globalThis);
