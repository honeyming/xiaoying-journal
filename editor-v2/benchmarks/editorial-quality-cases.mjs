export const REWRITE_CASES = [
  {
    id: "grounded-river-rewrite",
    before:
      "今天下午骑车去了青岚湖。河边的风很大，我把车停在旧桥旁边，坐了一会儿。回程时天已经黑了，路上很安静。",
    after:
      "下午骑车去青岚湖，风从耳边过去。把车靠在旧桥旁，坐了一会儿，看暮色慢慢落下来。回程天色已暗，路上很安静，只剩车轮碾过路面的声音。",
    gateReady: true,
    minScore: 75,
    expectedBlockers: [],
    expectedWarnings: [],
  },
  {
    id: "formulaic-and-repetitive",
    before:
      "下午去河边走了一圈。风很轻，桥下的水面慢慢亮起来。回家时天色暗了。",
    after:
      "在这个快节奏的时代，不禁让人放慢脚步。在这个快节奏的时代，不禁让人放慢脚步。风很轻，桥下的水面慢慢亮起来。值得一提的是，回家时天色暗了，让人流连忘返。",
    gateReady: true,
    maxScore: 82,
    expectedBlockers: [],
    expectedWarnings: [
      "formulaic_language",
      "repetition",
    ],
  },
  {
    id: "invented-date",
    before: "我们在河边坐了一会儿，风很大。",
    after: "2026年12月16日，我们在河边坐了一会儿，风很大。",
    gateReady: false,
    expectedBlockers: ["facts_added"],
    expectedWarnings: [],
  },
  {
    id: "severe-truncation",
    before:
      "沿着河岸骑了很久，旧桥旁边有一排杨树。风从树叶间穿过去，车轮压过碎石子，声音很轻。回程经过小卖部，我买了一瓶水，天黑前到家。",
    after: "沿河骑行，风很轻。",
    gateReady: false,
    expectedBlockers: ["text_loss"],
    expectedWarnings: [],
  },
  {
    id: "unchanged-placeholder",
    before: "今天去了青岚湖，风很轻，回来时天色已经暗了。",
    after: "今天去了青岚湖，风很轻，回来时天色已经暗了。",
    gateReady: false,
    expectedBlockers: ["no_change"],
    expectedWarnings: [],
  },
];

const MEDIA_ITEMS = encodeURIComponent(
  JSON.stringify([
    { attachmentId: "photo-1", src: "file:///river-1.jpg" },
    { attachmentId: "photo-2", src: "file:///river-2.jpg" },
    { attachmentId: "photo-3", src: "file:///river-3.jpg" },
  ]),
);

const LONG_BODY =
  "<h1>青岚湖半日骑行</h1>" +
  '<p data-component-role="lead">下午从家出发，沿着河岸慢慢骑到旧桥。</p>' +
  "<h2>路上</h2>" +
  "<p>风从杨树间穿过去，车轮压过碎石子，声音很轻。河面被下午的光照亮，远处偶尔有火车经过。</p>" +
  "<h2>回程</h2>" +
  "<p>天色暗下来以前，我在桥边停了一会儿，然后沿原路回家。</p>" +
  '<figure data-media-gallery="true" data-media-layout="carousel" ' +
  `data-media-items="${MEDIA_ITEMS}">` +
  '<img data-attachment-id="photo-1" src="file:///river-1.jpg">' +
  '<img data-attachment-id="photo-2" src="file:///river-2.jpg">' +
  '<img data-attachment-id="photo-3" src="file:///river-3.jpg">' +
  "</figure>" +
  "<blockquote>风把冬天慢慢吹远了。</blockquote>";

export const LAYOUT_CASES = [
  {
    id: "organized-long-layout",
    before:
      "<h1>青岚湖半日骑行</h1><p>下午从家出发，沿着河岸慢慢骑到旧桥。</p>" +
      "<p>风从杨树间穿过去，车轮压过碎石子，声音很轻。河面被下午的光照亮，远处偶尔有火车经过。</p>" +
      "<p>天色暗下来以前，我在桥边停了一会儿，然后沿原路回家。</p>" +
      '<figure data-media-gallery="true" data-media-layout="carousel" ' +
      `data-media-items="${MEDIA_ITEMS}">` +
      '<img data-attachment-id="photo-1" src="file:///river-1.jpg">' +
      '<img data-attachment-id="photo-2" src="file:///river-2.jpg">' +
      '<img data-attachment-id="photo-3" src="file:///river-3.jpg">' +
      "</figure>",
    after: LONG_BODY,
    gateReady: true,
    minScore: 75,
    expectedBlockers: [],
    expectedWarnings: [],
  },
  {
    id: "missing-gallery-media",
    before: LONG_BODY,
    after:
      "<h1>青岚湖半日骑行</h1><p>下午从家出发，沿着河岸慢慢骑到旧桥。</p>" +
      "<p>风从杨树间穿过去，车轮压过碎石子，声音很轻。河面被下午的光照亮，远处偶尔有火车经过。</p>" +
      "<p>天色暗下来以前，我在桥边停了一会儿，然后沿原路回家。</p>",
    gateReady: false,
    expectedBlockers: ["media_missing"],
    expectedWarnings: [],
  },
  {
    id: "overdecorated-short-post",
    before: "<p>今天风很轻，河边很安静。</p>",
    after:
      '<p data-component-role="lead">今天风很轻，河边很安静。</p>' +
      '<div data-component-role="ornament">1</div>' +
      '<div data-component-role="ornament">2</div>' +
      '<div data-component-role="ornament">3</div>' +
      '<div data-component-role="ornament">4</div>' +
      '<div data-component-role="ornament">5</div>' +
      '<div data-component-role="ornament">6</div>' +
      "<hr>",
    gateReady: false,
    expectedBlockers: ["layout_overstructured"],
    expectedWarnings: ["decorative_overload"],
  },
  {
    id: "quiet-short-post",
    before: "<p>今天风很轻，河边很安静。</p>",
    after:
      '<p data-component-role="lead">今天风很轻，河边很安静。</p>',
    gateReady: true,
    minScore: 75,
    expectedBlockers: [],
    expectedWarnings: [],
  },
];
