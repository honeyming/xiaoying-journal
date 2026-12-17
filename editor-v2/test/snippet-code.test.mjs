import assert from "node:assert/strict";
import test from "node:test";

import {
  expandSnippetHtml,
  snippetCssBlock,
  upsertSnippetCss,
  wrapInlineSnippetHtml,
  wrapSnippetHtml,
} from "../src/snippet-code.mjs";

test("replaces one marked CSS block", () => {
  const once = upsertSnippetCss("", "divider:dot", ".sp-a{color:red}");
  const twice = upsertSnippetCss(
    once,
    "divider:dot",
    ".sp-a{color:blue}",
  );
  assert.equal((twice.match(/\/\*sp:divider:dot\*\//g) || []).length, 1);
  assert.match(twice, /color:blue/);
  assert.doesNotMatch(twice, /color:red/);
});

test("keeps unrelated CSS while replacing one component", () => {
  const base = ".journal-document p { color: #222; }";
  const one = upsertSnippetCss(base, "divider:dot", ".sp-a{color:red}");
  const two = upsertSnippetCss(
    one,
    "divider:dot",
    ".sp-a{color:blue}",
  );
  assert.match(two, /\.journal-document p/);
  assert.match(two, /color:blue/);
});

test("round-trips encoded snippet HTML", () => {
  const html = '<div class="sp-divider-dot"><i></i></div>';
  const wrapper = wrapSnippetHtml({
    key: "structure:divider:dot",
    html,
  });
  assert.match(wrapper, /data-html-snippet="true"/);
  assert.match(wrapper, /data-snippet-id="structure:divider:dot"/);
  assert.equal(expandSnippetHtml(wrapper), html);
});

test("round-trips inline snippet HTML without turning it into a block", () => {
  const html =
    '<span class="journal-app-accessory xy-app-accessory" ' +
    'data-journal-accessory="portrait" data-accessory-align="inline">' +
    "<svg viewBox=\"0 0 10 10\"></svg></span>";
  const wrapper = wrapInlineSnippetHtml({
    key: "app:portrait:custom-avatar",
    html,
  });
  assert.match(wrapper, /^<span\b/);
  assert.match(wrapper, /data-inline-snippet="true"/);
  assert.equal(expandSnippetHtml(wrapper), html);
});

test("escapes untrusted ids and keeps CSS markers exact", () => {
  const block = snippetCssBlock("quote:bar", ".sp-quote{color:red}");
  assert.equal(
    block,
    "/*sp:quote:bar*/\n.sp-quote{color:red}\n/*sp-end:quote:bar*/",
  );
  const wrapper = wrapSnippetHtml({
    key: 'structure:"bad"',
    html: "<p>safe</p>",
  });
  assert.doesNotMatch(wrapper, /data-snippet-id=""bad""/);
});
