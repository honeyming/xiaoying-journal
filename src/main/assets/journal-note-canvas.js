(function(){
  "use strict";

  var MODULE_GROUPS=[
    {
      id:"base",
      label:"Base",
      icon:'<path d="M6 4h9l3 3v13H6z"></path><path d="M15 4v4h4"></path>',
      items:[
        {
          id:"title",
          label:"Title",
          html:"<h1>写下标题</h1>"
        },
        {
          id:"meta",
          label:"Meta",
          html:'<p data-component-role="note-meta">日期 · 天气 · 心情 · 地点</p>'
        },
        {
          id:"lead",
          label:"Lead",
          html:'<p data-component-role="lead">用一两句话写下这件事为什么值得留下。</p>'
        },
        {
          id:"section",
          label:"Section",
          html:"<h2>小节标题</h2>"
        },
        {
          id:"subhead",
          label:"Subhead",
          html:"<h3>更小的标题</h3>"
        },
        {
          id:"paragraph",
          label:"Paragraph",
          html:"<p>写下一个具体细节，让这一段从概括进入现场。</p>"
        },
        {
          id:"closing",
          label:"Closing",
          html:'<p data-component-role="closing">回到开头的问题，写下结论、变化或余味。</p>'
        },
        {
          id:"signature",
          label:"Signature",
          html:'<p data-component-role="signature">小樱随记</p>'
        }
      ]
    },
    {
      id:"text",
      label:"Text",
      icon:'<path d="M5 6h14M5 11h10M5 16h12"></path>',
      items:[
        {
          id:"quote",
          label:"Quote",
          html:[
            '<blockquote data-component-role="quote-card">',
            "<p>把最想留下的一句话写在这里。</p>",
            '<p data-component-role="quote-source">—— 写下来源</p>',
            "</blockquote>"
          ].join("")
        },
        {
          id:"highlight",
          label:"Highlight",
          html:'<p data-component-role="highlight">一句想让未来的自己记住的话。</p>'
        },
        {
          id:"callout",
          label:"Callout",
          html:'<blockquote data-component-role="callout"><p><strong>提示：</strong>在这里补充不打断正文的信息。</p></blockquote>'
        },
        {
          id:"tip",
          label:"Tip",
          html:'<blockquote data-component-role="tip"><p><strong>留给以后：</strong>写下一件想跟进的事。</p></blockquote>'
        },
        {
          id:"warning",
          label:"Warning",
          html:'<blockquote data-component-role="warning"><p><strong>注意：</strong>写下需要特别谨慎处理的内容。</p></blockquote>'
        },
        {
          id:"small-note",
          label:"Small note",
          html:'<p data-component-role="small-note">补充说明、出处或旁注。</p>'
        },
        {
          id:"divider",
          label:"Divider",
          html:"<hr>"
        },
        {
          id:"end-mark",
          label:"End mark",
          html:'<p data-component-role="end-mark">· · ·</p>'
        }
      ]
    },
    {
      id:"list",
      label:"Lists",
      icon:'<circle cx="6" cy="6" r="1"></circle><circle cx="6" cy="12" r="1"></circle><circle cx="6" cy="18" r="1"></circle><path d="M10 6h9M10 12h9M10 18h9"></path>',
      items:[
        {
          id:"bullets",
          label:"Bullets",
          html:"<ul><li>一个具体的细节</li><li>一句记得的话</li><li>一个还没有答案的问题</li></ul>"
        },
        {
          id:"checklist",
          label:"Checklist",
          html:'<ul data-component-role="checklist"><li>已经完成的事项</li><li>需要继续跟进的事项</li></ul>'
        },
        {
          id:"steps",
          label:"Steps",
          html:'<ol data-component-role="steps"><li>第一步：交代起点</li><li>第二步：写下行动或变化</li><li>第三步：说明结果</li></ol>'
        },
        {
          id:"numbered",
          label:"Numbered",
          html:"<ol><li>第一项</li><li>第二项</li><li>第三项</li></ol>"
        }
      ]
    },
    {
      id:"layout",
      label:"Layout",
      icon:'<rect x="4" y="5" width="16" height="14" rx="2"></rect><path d="M12 5v14M4 11h16"></path>',
      items:[
        {
          id:"two-columns",
          label:"2 columns",
          html:[
            '<div data-canvas-block="columns">',
            '<div data-canvas-block="column"><h3>左侧</h3><p>左边的内容。</p></div>',
            '<div data-canvas-block="column"><h3>右侧</h3><p>右边的内容。</p></div>',
            "</div>"
          ].join("")
        },
        {
          id:"three-columns",
          label:"3 columns",
          html:[
            '<div data-canvas-block="three-columns">',
            '<div data-canvas-block="column"><h3>一</h3><p>第一列。</p></div>',
            '<div data-canvas-block="column"><h3>二</h3><p>第二列。</p></div>',
            '<div data-canvas-block="column"><h3>三</h3><p>第三列。</p></div>',
            "</div>"
          ].join("")
        },
        {
          id:"timeline",
          label:"Timeline",
          html:[
            '<div data-canvas-block="timeline">',
            '<div data-canvas-block="timeline-item"><strong>上午</strong><p>从这里开始。</p></div>',
            '<div data-canvas-block="timeline-item"><strong>午后</strong><p>事情发生了变化。</p></div>',
            '<div data-canvas-block="timeline-item"><strong>傍晚</strong><p>留下最后的结果。</p></div>',
            "</div>"
          ].join("")
        },
        {
          id:"key-facts",
          label:"Key facts",
          html:[
            '<div data-canvas-block="facts">',
            '<div data-canvas-block="fact"><strong>地点</strong><p>补充地点</p></div>',
            '<div data-canvas-block="fact"><strong>人物</strong><p>补充人物</p></div>',
            '<div data-canvas-block="fact"><strong>时间</strong><p>补充时间</p></div>',
            '<div data-canvas-block="fact"><strong>关键词</strong><p>补充关键词</p></div>',
            "</div>"
          ].join("")
        },
        {
          id:"stats",
          label:"Stats",
          html:[
            '<div data-canvas-block="stats">',
            '<div data-canvas-block="stat"><strong>12</strong><p>公里</p></div>',
            '<div data-canvas-block="stat"><strong>2h</strong><p>用时</p></div>',
            "</div>"
          ].join("")
        },
        {
          id:"comparison",
          label:"Compare",
          html:[
            '<div data-canvas-block="comparison">',
            '<div data-canvas-block="comparison-item"><h3>之前</h3><p>原来是什么样。</p></div>',
            '<div data-canvas-block="comparison-item"><h3>之后</h3><p>后来发生了什么。</p></div>',
            "</div>"
          ].join("")
        }
      ]
    },
    {
      id:"media",
      label:"Media",
      icon:'<rect x="4" y="5" width="16" height="14" rx="2"></rect><circle cx="9" cy="10" r="1.5"></circle><path d="m6 17 4-4 3 3 2-2 3 3"></path>',
      items:[
        {
          id:"photo-slot",
          label:"Photo",
          html:'<p data-component-role="media-slot">图片位：在 Add → Photo 插入图片</p>'
        },
        {
          id:"caption",
          label:"Caption",
          html:'<p data-component-role="caption">图注：画面里是谁、在哪里、为什么值得被看见。</p>'
        },
        {
          id:"photo-pair",
          label:"2 photos",
          html:[
            '<div data-canvas-block="columns">',
            '<div data-canvas-block="column"><p data-component-role="media-slot">图片一</p></div>',
            '<div data-canvas-block="column"><p data-component-role="media-slot">图片二</p></div>',
            "</div>"
          ].join("")
        },
        {
          id:"video-slot",
          label:"Video",
          html:'<p data-component-role="media-slot">视频位：在 Add → Video 插入视频</p>'
        },
        {
          id:"audio-slot",
          label:"Audio",
          html:'<p data-component-role="media-slot">声音位：在 Add → Audio 插入音频</p>'
        }
      ]
    },
    {
      id:"data",
      label:"Data",
      icon:'<rect x="4" y="5" width="16" height="14" rx="2"></rect><path d="M4 10h16M10 5v14M16 5v14"></path>',
      items:[
        {
          id:"table",
          label:"Table",
          html:[
            '<table class="journal-simple-table" data-simple-table="true"><tbody>',
            "<tr><td><strong>项目</strong></td><td><strong>内容</strong></td></tr>",
            "<tr><td>第一行</td><td>补充内容</td></tr>",
            "<tr><td>第二行</td><td>补充内容</td></tr>",
            "</tbody></table>"
          ].join("")
        },
        {
          id:"code",
          label:"Code",
          html:"<pre><code>在这里写代码或原文。</code></pre>"
        },
        {
          id:"link-card",
          label:"Link",
          html:'<a data-component-role="link-card" href="https://example.com"><strong>链接标题</strong><span>example.com</span></a>'
        },
        {
          id:"custom",
          label:"HTML block",
          html:'<div data-canvas-block="section"><p>在这里写自定义 HTML。</p></div>'
        }
      ]
    },
    {
      id:"memory",
      label:"Memory",
      icon:'<path d="M7 5h10v14l-5-3-5 3z"></path><path d="M9 9h6M9 12h4"></path>',
      items:[
        {
          id:"reflection",
          label:"Reflection",
          html:[
            '<blockquote data-canvas-block="reflection">',
            "<p><strong>值得想一想</strong></p>",
            "<p>这一次真正想明白的是什么？</p>",
            "</blockquote>"
          ].join("")
        },
        {
          id:"dialogue",
          label:"Dialogue",
          html:[
            '<div data-canvas-block="dialogue">',
            '<div data-canvas-block="dialogue-line"><strong>妈</strong><p>你忙不忙？</p></div>',
            '<div data-canvas-block="dialogue-line"><strong>我</strong><p>不忙，我回来。</p></div>',
            "</div>"
          ].join("")
        },
        {
          id:"memory-photo",
          label:"Memory photo",
          html:[
            '<div data-canvas-block="memory-photo">',
            '<p data-component-role="media-slot">回忆照片：在 Add → Photo 插入图片</p>',
            '<p data-component-role="caption">手写批注：为什么这张照片值得留下。</p>',
            "</div>"
          ].join("")
        },
        {
          id:"takeaways",
          label:"Takeaways",
          html:[
            '<div data-canvas-block="takeaways">',
            '<div data-canvas-block="takeaway"><strong>01</strong><p>第一件想明白的事。</p></div>',
            '<div data-canvas-block="takeaway"><strong>02</strong><p>第二件想明白的事。</p></div>',
            '<div data-canvas-block="takeaway"><strong>03</strong><p>第三件想明白的事。</p></div>',
            "</div>"
          ].join("")
        },
        {
          id:"time-capsule",
          label:"Time capsule",
          html:[
            '<blockquote data-canvas-block="time-capsule">',
            "<p><strong>写给一年后的自己</strong></p>",
            "<p>如果明年再读到这里，我希望你已经……</p>",
            "</blockquote>"
          ].join("")
        },
        {
          id:"relics",
          label:"Relics",
          html:[
            '<div data-canvas-block="relics">',
            '<div data-canvas-block="relic"><strong>旧物名称</strong><p>它从哪里来，为什么留下。</p><span>1999</span></div>',
            '<div data-canvas-block="relic"><strong>另一件旧物</strong><p>与它有关的一段记忆。</p><span>今年</span></div>',
            "</div>"
          ].join("")
        }
      ]
    },
    {
      id:"journey",
      label:"Journey",
      icon:'<path d="M5 18c4-9 10-9 14 0"></path><circle cx="5" cy="18" r="2"></circle><circle cx="19" cy="18" r="2"></circle><path d="M12 4v9"></path>',
      items:[
        {
          id:"route-map",
          label:"Route",
          html:[
            '<div data-canvas-block="route">',
            "<p><strong>柳岸</strong> → 松桥 → 白鹭湾 → 灯塔角</p>",
            '<p data-component-role="small-note">4 站 · 240 km · 3 天</p>',
            "</div>"
          ].join("")
        },
        {
          id:"gear-list",
          label:"Gear",
          html:[
            '<div data-canvas-block="gear">',
            '<div data-canvas-block="gear-item"><strong>骑行手套</strong><p>两副</p></div>',
            '<div data-canvas-block="gear-item"><strong>补胎工具</strong><p>随车</p></div>',
            '<div data-canvas-block="gear-item"><strong>备用油壶</strong><p>2L</p></div>',
            "</div>"
          ].join("")
        },
        {
          id:"vlog-card",
          label:"VLOG",
          html:[
            '<div data-canvas-block="vlog">',
            '<p data-component-role="media-slot">VLOG 视频位：在 Add → Video 插入视频</p>',
            "<p><strong>DAY 01 · 06:24</strong></p>",
            '<p data-component-role="small-note">GoPro · 4K · 出发</p>',
            "</div>"
          ].join("")
        }
      ]
    }
  ];

  var TEMPLATES=[
    {
      id:"diary",
      label:"Diary",
      html:[
        "<h1>今天的标题</h1>",
        '<p data-component-role="note-meta">日期 · 天气 · 心情 · 地点</p>',
        '<p data-component-role="lead">从今天最想留下的一件事开始。</p>',
        '<div data-canvas-block="facts">',
        '<div data-canvas-block="fact"><strong>天气</strong><p>光线、温度与空气</p></div>',
        '<div data-canvas-block="fact"><strong>心情</strong><p>此刻最主要的感受</p></div>',
        '<div data-canvas-block="fact"><strong>地点</strong><p>今天停留最久的地方</p></div>',
        '<div data-canvas-block="fact"><strong>关键词</strong><p>今天的关键词</p></div>',
        "</div>",
        "<h2>清晨</h2>",
        "<p>写下醒来时的光线、声音，以及最先想到的事。</p>",
        '<div data-canvas-block="timeline">',
        '<div data-canvas-block="timeline-item"><strong>上午</strong><p>留下一个具体片段。</p></div>',
        '<div data-canvas-block="timeline-item"><strong>午后</strong><p>事情在这里发生变化。</p></div>',
        '<div data-canvas-block="timeline-item"><strong>夜晚</strong><p>写下这一天最后的感受。</p></div>',
        "</div>",
        '<div data-canvas-block="columns">',
        '<div data-canvas-block="column"><p data-component-role="media-slot">图片一</p></div>',
        '<div data-canvas-block="column"><p data-component-role="media-slot">图片二</p></div>',
        "</div>",
        '<p data-component-role="caption">图注：画面里发生了什么。</p>',
        '<blockquote data-component-role="quote-card"><p>今天最想留下的一句话。</p><p data-component-role="quote-source">—— 写下来源</p></blockquote>',
        "<h2>留下与放下</h2>",
        '<ul data-component-role="checklist"><li>今天完成的一件事</li><li>今天放下的一件事</li><li>明天想继续的一件事</li></ul>',
        '<blockquote data-component-role="small-note"><p>补充一个不重要但舍不得忘记的小细节。</p></blockquote>',
        "<h2>余味</h2>",
        '<p data-component-role="closing">这一天给未来留下了什么。</p>',
        '<p data-component-role="signature">小樱随记</p>'
      ].join("\n")
    },
    {
      id:"long-journal",
      label:"Long journal",
      html:[
        "<h1>五月，重新整理书桌</h1>",
        '<p data-component-role="note-meta">2026 · 05 · 16 · 书房 · 平静</p>',
        '<p data-component-role="lead">花了一个下午，把堆满杂物的书桌清了出来。</p>',
        '<div data-canvas-block="facts">',
        '<div data-canvas-block="fact"><strong>地点</strong><p>书房 · 窗边</p></div>',
        '<div data-canvas-block="fact"><strong>人物</strong><p>我一个人</p></div>',
        '<div data-canvas-block="fact"><strong>天气</strong><p>晴，23℃</p></div>',
        '<div data-canvas-block="fact"><strong>关键词</strong><p>旧笔记本 · 木盒 · 留下</p></div>',
        "</div>",
        '<div data-canvas-block="toc"><p><strong>目录</strong></p><p>清空桌面 · 抽屉里的三个本子 · 一场对话 · 想明白的事</p></div>',
        "<h2>清空桌面的时候</h2>",
        "<p>阳光落在键盘右上角，灰尘在光里看得很清楚。我把桌上的纸、线材和小物件分成三堆。</p>",
        '<div data-canvas-block="memory-photo">',
        '<p data-component-role="media-slot">整理前的书桌：摊开的笔记本、台灯和一盆绿植</p>',
        '<p data-component-role="caption">手写批注：真正占地方的是不是那些一直没用、却舍不得收起来的东西。</p>',
        "</div>",
        "<h2>抽屉里的三个本子</h2>",
        "<p>最里面压着三本旧笔记，封面已经磨白，纸页却没有受潮。翻开时，夹在里面的便签轻轻掉在桌上。</p>",
        '<div data-canvas-block="dialogue">',
        '<div data-canvas-block="dialogue-line"><strong>我</strong><p>这些旧本子还留着吗？</p></div>',
        '<div data-canvas-block="dialogue-line"><strong>朋友</strong><p>留一本故事最多的，剩下的拍照存下来。</p></div>',
        '<div data-canvas-block="dialogue-line"><strong>我</strong><p>那今天就从这一本开始。</p></div>',
        "</div>",
        '<blockquote data-component-role="quote-card"><p>东西留着，是因为它还能提醒你继续写下去。</p><p data-component-role="quote-source">—— 贴在桌角的便签</p></blockquote>',
        '<div data-canvas-block="reflection"><p><strong>值得想一想</strong></p><p>整理不是把过去清空，而是把真正想继续做的事摆回眼前。</p></div>',
        '<div data-canvas-block="takeaways">',
        '<div data-canvas-block="takeaway"><strong>01</strong><p>先清空桌面，再决定什么值得留下。</p></div>',
        '<div data-canvas-block="takeaway"><strong>02</strong><p>给常用物品固定位置，比反复收纳更省力。</p></div>',
        '<div data-canvas-block="takeaway"><strong>03</strong><p>每天留十分钟，把桌面还给下一件想做的事。</p></div>',
        "</div>",
        '<div data-canvas-block="relics">',
        '<div data-canvas-block="relic"><strong>蓝布面笔记本</strong><p>写满了旧计划，也留着几页没有完成的草稿。</p><span>2020</span></div>',
        '<div data-canvas-block="relic"><strong>旧木盒</strong><p>刚好装下书签、便签和两支常用的笔。</p><span>今年</span></div>',
        "</div>",
        '<div data-canvas-block="comparison">',
        '<div data-canvas-block="comparison-item"><h3>整理前</h3><p>文件、充电线和小物件叠在一起，每次找东西都要先挪开一层。</p></div>',
        '<div data-canvas-block="comparison-item"><h3>整理后</h3><p>桌面只剩台灯、笔记本和一杯水，坐下就能开始写。</p></div>',
        "</div>",
        '<details><summary>旧物补充说明</summary><p>木盒底下还压着一张旧明信片，背面写着「慢一点，也算在往前走」。</p></details>',
        '<div data-canvas-block="time-capsule"><p><strong>写给三个月后的自己</strong></p><p>如果三个月后再读到这里，希望这张桌子还像今天一样清爽。</p></div>',
        '<ul data-component-role="checklist"><li>每天睡前收好文具</li><li>给抽屉贴上分类标签</li><li>周末擦一次台灯</li></ul>',
        "<h2>余味</h2>",
        '<p data-component-role="closing">桌面清空以后，脑子也像腾出了一小块地方。</p>',
        '<p data-component-role="signature">小樱随记 · 2026 年 5 月 16 日</p>'
      ].join("\n")
    },
    {
      id:"note",
      label:"Note",
      html:[
        "<h1>笔记主题</h1>",
        '<p data-component-role="lead">这份笔记要解决的问题、结论和用途。</p>',
        '<div data-canvas-block="facts">',
        '<div data-canvas-block="fact"><strong>主题</strong><p>补充主题</p></div>',
        '<div data-canvas-block="fact"><strong>来源</strong><p>补充来源</p></div>',
        '<div data-canvas-block="fact"><strong>状态</strong><p>整理中</p></div>',
        "</div>",
        "<h2>核心结论</h2>",
        '<ul data-component-role="checklist"><li>先写下最重要的结论</li><li>补充限制条件</li><li>记录仍需确认的部分</li></ul>',
        "<h2>展开</h2>",
        "<h3>依据</h3>",
        "<p>记录事实、原文、数据和推理过程。</p>",
        '<div data-canvas-block="columns">',
        '<div data-canvas-block="column"><h3>已知</h3><ul><li>确定的事实</li><li>可复核的数据</li></ul></div>',
        '<div data-canvas-block="column"><h3>未知</h3><ul><li>仍未确认的信息</li><li>需要继续追踪的问题</li></ul></div>',
        "</div>",
        '<p data-component-role="media-slot">附件 / 截图 / 文档图片位</p>',
        '<p data-component-role="caption">图注：说明材料来自哪里、展示什么。</p>',
        '<table class="journal-simple-table" data-simple-table="true"><tbody>',
        "<tr><td><strong>来源</strong></td><td><strong>结论</strong></td><td><strong>可信度</strong></td></tr>",
        "<tr><td>来源一</td><td>这里写摘要</td><td>高 / 中 / 低</td></tr>",
        "</tbody></table>",
        "<h3>行动</h3>",
        '<ol data-component-role="steps"><li>下一步要做什么</li><li>由谁完成</li><li>何时回看</li></ol>',
        '<a data-component-role="link-card" href="https://example.com"><strong>相关资料</strong><span>补充链接与来源</span></a>',
        '<blockquote data-component-role="quote-card"><p>摘录一段值得保留的原文。</p><p data-component-role="quote-source">—— 出处</p></blockquote>',
        '<p data-component-role="highlight">这份笔记最需要被未来记住的一句话。</p>',
        '<blockquote data-component-role="tip"><p><strong>待确认：</strong>列出下一次检索或验证的问题。</p></blockquote>'
      ].join("\n")
    },
    {
      id:"essay",
      label:"Essay",
      html:[
        "<h1>文章标题</h1>",
        '<p data-component-role="lead">用一句话提出全文的核心判断，并说明为什么值得讨论。</p>',
        "<h2>问题的起点</h2>",
        "<p>从一个具体场景、疑问或矛盾进入主题，让读者理解问题为何出现。</p>",
        "<p>交代关键背景，但只保留与核心判断直接相关的信息。</p>",
        '<blockquote data-component-role="quote-card"><p>引入一句能够推进论证的引文、对话或事实。</p><p data-component-role="quote-source">—— 来源</p></blockquote>',
        "<h2>第一层理由</h2>",
        "<p>提出第一个论点，并用事实、经验或例子支撑。</p>",
        '<div data-canvas-block="stats">',
        '<div data-canvas-block="stat"><strong>01</strong><p>第一个关键证据</p></div>',
        '<div data-canvas-block="stat"><strong>02</strong><p>第二个关键证据</p></div>',
        "</div>",
        "<h3>可能存在的反例</h3>",
        "<p>说明不成立的情形，修正过强或过窄的判断。</p>",
        "<h2>第二层理由</h2>",
        "<p>从另一个角度继续推进，连接个人经验和更大的语境。</p>",
        '<div data-canvas-block="columns">',
        '<div data-canvas-block="column"><h3>支持</h3><p>哪些经验与证据支持这个判断。</p></div>',
        '<div data-canvas-block="column"><h3>保留</h3><p>哪些事实要求我们保持谨慎。</p></div>',
        "</div>",
        '<p data-component-role="media-slot">照片 / 图表 / 场景图片位</p>',
        '<p data-component-role="caption">图注：补充画面与论证之间的关系。</p>',
        '<p data-component-role="highlight">把全文最值得记住的判断放在这里。</p>',
        '<blockquote data-component-role="small-note"><p>旁注：这里可以补充不适合进入正文的个人观察。</p></blockquote>',
        "<h2>结论</h2>",
        '<p data-component-role="closing">回到开头的问题，说明认识发生了什么变化。</p>'
      ].join("\n")
    },
    {
      id:"academic",
      label:"Academic",
      html:[
        "<h1>研究标题：问题、方法与发现</h1>",
        '<p data-component-role="note-meta">作者 · 机构 · 日期 · 版本</p>',
        "<h2>摘要</h2>",
        "<p>用 150–250 字说明研究问题、数据或方法、主要发现和结论。避免在摘要中引入未展开的新概念。</p>",
        "<p><strong>关键词：</strong>关键词一；关键词二；关键词三；关键词四</p>",
        "<h2>1. 引言</h2>",
        "<p>交代研究背景、现有研究的不足，以及本文要回答的问题。</p>",
        '<p data-component-role="highlight">研究问题：在这里写出一个清晰、可检验的问题。</p>',
        '<div data-canvas-block="facts">',
        '<div data-canvas-block="fact"><strong>研究问题</strong><p>一句话问题</p></div>',
        '<div data-canvas-block="fact"><strong>研究设计</strong><p>实验 / 观察 / 访谈 / 文本分析</p></div>',
        '<div data-canvas-block="fact"><strong>样本</strong><p>数量与来源</p></div>',
        '<div data-canvas-block="fact"><strong>预注册</strong><p>链接或说明</p></div>',
        "</div>",
        "<h2>2. 方法</h2>",
        "<p>说明研究对象、材料、工具、步骤和分析策略。任何关键条件都应可以被复核。</p>",
        '<table class="journal-simple-table" data-simple-table="true"><tbody>',
        "<tr><td><strong>项目</strong></td><td><strong>说明</strong></td></tr>",
        "<tr><td>样本 / 材料</td><td>数量、来源与筛选标准</td></tr>",
        "<tr><td>变量 / 指标</td><td>测量方式与单位</td></tr>",
        "<tr><td>分析方法</td><td>模型、检验或编码流程</td></tr>",
        "</tbody></table>",
        '<p data-component-role="media-slot">研究流程图或图表位</p>',
        '<p data-component-role="caption">图 1：说明流程图的关键节点与判定条件。</p>',
        '<blockquote data-component-role="callout"><p><strong>伦理与数据：</strong>知情同意、匿名化、数据保存与访问权限。</p></blockquote>',
        "<h2>3. 结果</h2>",
        "<p>先陈述事实，再解释含义。把图表标题、样本量和统计信息写完整。</p>",
        "<h2>4. 讨论</h2>",
        "<p>将结果与已有研究对照，说明一致、冲突和可能的解释，并明确局限。</p>",
        '<div data-canvas-block="comparison">',
        '<div data-canvas-block="comparison-item"><h3>主要贡献</h3><p>本文增加了什么证据或理论。</p></div>',
        '<div data-canvas-block="comparison-item"><h3>主要局限</h3><p>样本、测量、偏差与外推边界。</p></div>',
        "</div>",
        "<h3>附录与补充材料</h3>",
        '<ul data-component-role="checklist"><li>补充表格</li><li>代码与数据说明</li><li>敏感性分析</li><li>伦理审批编号</li></ul>',
        "<h2>5. 结论</h2>",
        '<p data-component-role="closing">概括最有证据支持的结论，不扩展到数据无法支持的范围。</p>',
        "<h2>参考文献</h2>",
        "<ol><li>作者，年份。《题名》。期刊 / 出版社。</li><li>补充第二项来源。</li></ol>"
      ].join("\n")
    },
    {
      id:"report",
      label:"Report",
      html:[
        "<h1>报告标题</h1>",
        '<p data-component-role="note-meta">提交对象 · 日期 · 负责人 · 版本</p>',
        "<h2>执行摘要</h2>",
        "<p>用三段以内的文字说明背景、关键结论和建议决策。</p>",
        '<div data-canvas-block="stats">',
        '<div data-canvas-block="stat"><strong>3</strong><p>关键发现</p></div>',
        '<div data-canvas-block="stat"><strong>5</strong><p>建议动作</p></div>',
        "</div>",
        "<h2>背景与目标</h2>",
        "<p>为什么开展这项工作，当前处于什么状态，决策者需要解决什么问题。</p>",
        '<div data-canvas-block="timeline">',
        '<div data-canvas-block="timeline-item"><strong>背景</strong><p>问题从哪里开始。</p></div>',
        '<div data-canvas-block="timeline-item"><strong>当前</strong><p>目前已经掌握什么。</p></div>',
        '<div data-canvas-block="timeline-item"><strong>决策</strong><p>本次报告希望推动什么决定。</p></div>',
        "</div>",
        "<h2>发现</h2>",
        '<div data-canvas-block="columns">',
        '<div data-canvas-block="column"><h3>发现一</h3><p>结论与证据。</p></div>',
        '<div data-canvas-block="column"><h3>发现二</h3><p>结论与证据。</p></div>',
        "</div>",
        "<h2>数据与证据</h2>",
        '<table class="journal-simple-table" data-simple-table="true"><tbody>',
        "<tr><td><strong>指标</strong></td><td><strong>数值</strong></td><td><strong>判断</strong></td></tr>",
        "<tr><td>指标一</td><td>—</td><td>—</td></tr>",
        "</tbody></table>",
        '<p data-component-role="media-slot">图表、截图或流程图</p>',
        '<p data-component-role="caption">图注：说明数据口径和图表来源。</p>',
        "<h2>建议</h2>",
        '<ol data-component-role="steps"><li>立即执行的动作。</li><li>需要协调或审批的动作。</li><li>后续观察与复盘。</li></ol>',
        '<a data-component-role="link-card" href="https://example.com"><strong>相关材料</strong><span>数据表、附录或项目链接</span></a>',
        '<ul data-component-role="checklist"><li>确认负责人</li><li>确认预算与资源</li><li>确认时间表</li><li>确认成功指标</li></ul>',
        '<blockquote data-component-role="warning"><p><strong>风险：</strong>列出约束、依赖和可能失败的环节。</p></blockquote>'
      ].join("\n")
    },
    {
      id:"reading",
      label:"Reading note",
      html:[
        "<h1>阅读笔记：书名或文章名</h1>",
        '<p data-component-role="note-meta">作者 · 出版年份 · 阅读日期 · 评分</p>',
        '<p data-component-role="lead">这份材料试图回答什么，它在我的知识结构中处于什么位置。</p>',
        "<h2>核心问题</h2>",
        "<p>用自己的语言复述作者的问题，不先评价。</p>",
        '<blockquote data-component-role="quote-card"><p>原书或原文中最关键的一段。</p><p data-component-role="quote-source">—— 页码 / 位置</p></blockquote>',
        "<h2>主要论点</h2>",
        "<ul><li>论点一及其依据</li><li>论点二及其依据</li><li>论点三及其依据</li></ul>",
        '<div data-canvas-block="stats">',
        '<div data-canvas-block="stat"><strong>4.5</strong><p>个人评分</p></div>',
        '<div data-canvas-block="stat"><strong>3</strong><p>关键论点</p></div>',
        "</div>",
        "<h2>证据与局限</h2>",
        '<div data-canvas-block="comparison">',
        '<div data-canvas-block="comparison-item"><h3>有力的证据</h3><p>数据、案例或推理。</p></div>',
        '<div data-canvas-block="comparison-item"><h3>未解决的问题</h3><p>反例、空白或假设。</p></div>',
        "</div>",
        "<h3>证据摘录</h3>",
        '<table class="journal-simple-table" data-simple-table="true"><tbody>',
        "<tr><td><strong>位置</strong></td><td><strong>证据</strong></td><td><strong>评论</strong></td></tr>",
        "<tr><td>p. 00</td><td>这里写原文或数据</td><td>它支持什么论点</td></tr>",
        "</tbody></table>",
        "<h2>与我有关</h2>",
        '<p data-component-role="highlight">这段阅读改变了我原来的哪个判断？</p>',
        '<a data-component-role="link-card" href="https://example.com"><strong>延伸阅读</strong><span>相关论文、书评或资料</span></a>',
        '<blockquote data-component-role="tip"><p><strong>下一步：</strong>继续读什么、验证什么、写下什么。</p></blockquote>'
        ,'<p data-component-role="end-mark">· · ·</p>'
      ].join("\n")
    },
    {
      id:"travel",
      label:"Travel log",
      html:[
        "<h1>路线或旅程标题</h1>",
        '<p data-component-role="note-meta">日期 · 起点 · 终点 · 同行者</p>',
        '<div data-canvas-block="stats">',
        '<div data-canvas-block="stat"><strong>0 km</strong><p>距离</p></div>',
        '<div data-canvas-block="stat"><strong>0 h</strong><p>用时</p></div>',
        "</div>",
        "<h2>路线</h2>",
        '<div data-canvas-block="timeline">',
        '<div data-canvas-block="timeline-item"><strong>起点</strong><p>出发时间与第一印象。</p></div>',
        '<div data-canvas-block="timeline-item"><strong>途中</strong><p>路线变化、停留点与意外。</p></div>',
        '<div data-canvas-block="timeline-item"><strong>终点</strong><p>到达时的状态。</p></div>',
        "</div>",
        "<h2>沿途画面</h2>",
        '<div data-canvas-block="columns">',
        '<div data-canvas-block="column"><p data-component-role="media-slot">照片一</p></div>',
        '<div data-canvas-block="column"><p data-component-role="media-slot">照片二</p></div>',
        "</div>",
        '<p data-component-role="caption">图注：这是在哪里、光线如何、当时正在发生什么。</p>',
        '<blockquote data-component-role="quote-card"><p>途中听到的一句话，或当时突然出现的感受。</p><p data-component-role="quote-source">—— 地点 / 人物</p></blockquote>',
        "<h2>花费与补给</h2>",
        '<table class="journal-simple-table" data-simple-table="true"><tbody>',
        "<tr><td><strong>项目</strong></td><td><strong>费用 / 数量</strong></td></tr>",
        "<tr><td>交通</td><td>—</td></tr><tr><td>饮食</td><td>—</td></tr>",
        "</tbody></table>",
        "<h2>装备检查</h2>",
        '<ul data-component-role="checklist"><li>证件与钥匙</li><li>水与补给</li><li>充电设备</li><li>雨具与保暖层</li></ul>',
        '<a data-component-role="link-card" href="https://example.com"><strong>路线链接</strong><span>地图、轨迹或导航页面</span></a>',
        '<blockquote data-component-role="warning"><p><strong>安全提示：</strong>写下天气、路况或需要避免的时段。</p></blockquote>',
        '<p data-component-role="closing">如果再来一次，我会保留什么、改变什么。</p>'
      ].join("\n")
    },
    {
      id:"travel-story",
      label:"Travel story",
      html:[
        "<h1>向东，沿湖慢行</h1>",
        '<p data-component-role="note-meta">2026 · 06 · 06 — 06 · 08 · 环湖慢行 · 3 天</p>',
        '<p data-component-role="lead">从柳岸出发，经过松桥、白鹭湾，抵达灯塔角。三天，一辆车，清晨出发。</p>',
        '<div data-canvas-block="route">',
        "<p><strong>柳岸</strong> → 松桥 → 白鹭湾 → 灯塔角</p>",
        '<p data-component-role="small-note">240 km · 最高海拔 428 m · 1 位骑手</p>',
        "</div>",
        '<div data-canvas-block="stats">',
        '<div data-canvas-block="stat"><strong>3 天</strong><p>行程</p></div>',
        '<div data-canvas-block="stat"><strong>240 km</strong><p>总里程</p></div>',
        '<div data-canvas-block="stat"><strong>428 m</strong><p>最高海拔</p></div>',
        '<div data-canvas-block="stat"><strong>1 台</strong><p>同行车辆</p></div>',
        "</div>",
        "<h2>DAY 01 · 出发</h2>",
        "<p>清晨的薄雾还贴在路面上。沿湖滨路骑出柳岸时，第一束光刚越过树梢。</p>",
        '<div data-canvas-block="timeline">',
        '<div data-canvas-block="timeline-item"><strong>06:20</strong><p>柳岸集合</p></div>',
        '<div data-canvas-block="timeline-item"><strong>09:40</strong><p>松桥早餐</p></div>',
        '<div data-canvas-block="timeline-item"><strong>13:10</strong><p>白鹭湾休整</p></div>',
        '<div data-canvas-block="timeline-item"><strong>17:30</strong><p>抵达灯塔角</p></div>',
        "</div>",
        "<h2>沿途画面</h2>",
        '<div data-canvas-block="columns">',
        '<div data-canvas-block="column"><p data-component-role="media-slot">柳岸清晨的薄雾</p></div>',
        '<div data-canvas-block="column"><p data-component-role="media-slot">白鹭湾岸边的长路</p></div>',
        "</div>",
        '<p data-component-role="caption">图注：拍下出发时的天气、路牌和第一段湖岸线。</p>',
        '<div data-canvas-block="vlog">',
        '<p data-component-role="media-slot">VLOG 视频位：在 Add → Video 插入视频</p>',
        "<p><strong>DAY 02 · 04:12</strong></p>",
        '<p data-component-role="small-note">运动相机 · 1080p · 车载</p>',
        "</div>",
        '<blockquote data-component-role="quote-card"><p>路不必很远，能让人慢下来就够。</p><p data-component-role="quote-source">—— 白鹭湾 · 6 月 7 日</p></blockquote>',
        '<div data-canvas-block="gear">',
        '<div data-canvas-block="gear-item"><strong>头盔与手套</strong><p>已带</p></div>',
        '<div data-canvas-block="gear-item"><strong>薄雨衣</strong><p>已带</p></div>',
        '<div data-canvas-block="gear-item"><strong>补胎工具</strong><p>随车 · 已带</p></div>',
        '<div data-canvas-block="gear-item"><strong>保温水杯</strong><p>已带</p></div>',
        "</div>",
        '<blockquote data-component-role="warning"><p><strong>下次注意：</strong>湖边风大，清晨和傍晚要多带一层保暖衣物，雨具放在随手可取的位置。</p></blockquote>',
        '<p data-component-role="highlight">三天之后留下的，不只是里程数，还有一路逐渐放慢的心。</p>',
        "<h2>灯塔角，最后一晚</h2>",
        '<p data-component-role="closing">把车停好，回头看这一路，真正想记住的不是速度，而是停下来时看见的光。</p>',
        '<p data-component-role="signature">小樱随记 · 2026 年 6 月 8 日 · 灯塔角</p>'
      ].join("\n")
    }
  ];
  var PAGE_PARTS=[
    {
      id:"polaroids",
      label:"Polaroids",
      group:"Photos",
      themeStyleId:"littleh-long-journal",
      html:[
        '<section class="block">',
        '<div class="polaroids">',
        '<figure class="polaroid"><div class="ph">📷</div><div class="cap">照片说明</div></figure>',
        '<figure class="polaroid"><div class="ph">📷</div><div class="cap">照片说明</div></figure>',
        "</div></section>"
      ].join("")
    },
    {
      id:"side-story",
      label:"Side story",
      group:"Story",
      themeStyleId:"littleh-long-journal",
      html:[
        '<section class="block side">',
        '<div class="pic">📷</div>',
        '<div class="txt">照片旁的说明文字。',
        '<span class="cap">时间、地点或一句补充</span></div>',
        "</section>"
      ].join("")
    },
    {
      id:"filmstrip",
      label:"Filmstrip",
      group:"Photos",
      themeStyleId:"littleh-travel-story",
      html:[
        '<section class="block">',
        '<div class="filmstrip">',
        '<div class="fr">📷</div>',
        '<div class="fr">📷</div>',
        '<div class="fr">📷</div>',
        "</div></section>"
      ].join("")
    },
    {
      id:"quote",
      label:"Quote",
      group:"Text",
      themeStyleId:"littleh-long-journal",
      html:[
        '<section class="block"><blockquote class="quote">',
        "把最想留下的一句话写在这里。",
        '<span class="from">来源</span>',
        "</blockquote></section>"
      ].join("")
    },
    {
      id:"points",
      label:"Points",
      group:"Text",
      themeStyleId:"littleh-long-journal",
      html:[
        '<section class="block">',
        '<div class="points">',
        '<div class="pt"><div class="n">01</div><div class="t">第一件想明白的事。</div></div>',
        '<div class="pt"><div class="n">02</div><div class="t">第二件想明白的事。</div></div>',
        '<div class="pt"><div class="n">03</div><div class="t">第三件想明白的事。</div></div>',
        "</div></section>"
      ].join("")
    },
    {
      id:"timeline",
      label:"Timeline",
      group:"Story",
      themeStyleId:"littleh-long-journal",
      html:[
        '<section class="block"><div class="timeline">',
        '<div class="tl"><div class="t">09:00</div><div class="d">从这里开始</div></div>',
        '<div class="tl"><div class="t">14:00</div><div class="d">事情发生变化</div></div>',
        '<div class="tl"><div class="t">20:00</div><div class="d">留下最后一笔</div></div>',
        "</div></section>"
      ].join("")
    },
    {
      id:"comparison",
      label:"Comparison",
      group:"Story",
      themeStyleId:"littleh-long-journal",
      html:[
        '<section class="block"><div class="vs">',
        '<div class="col"><div class="k">之前</div><div class="t">原来是什么样。</div></div>',
        '<div class="mid">→</div>',
        '<div class="col"><div class="k">后来</div><div class="t">现在发生了什么变化。</div></div>',
        "</div></section>"
      ].join("")
    },
    {
      id:"relics",
      label:"Relics",
      group:"Memory",
      themeStyleId:"littleh-long-journal",
      html:[
        '<section class="block"><div class="relics">',
        '<div class="r"><div class="ic">📦</div><div class="bd"><div class="t">旧物名称</div><div class="d">它从哪里来，为什么留下。</div></div><div class="yr">年份</div></div>',
        '<div class="r"><div class="ic">📷</div><div class="bd"><div class="t">另一件旧物</div><div class="d">与它有关的一段记忆。</div></div><div class="yr">年份</div></div>',
        "</div></section>"
      ].join("")
    },
    {
      id:"note",
      label:"Note",
      group:"Text",
      themeStyleId:"littleh-long-journal",
      html:[
        '<section class="block note">',
        '<div class="h">记一笔</div>',
        "<p>在这里补一句不想打断正文的说明。</p>",
        "</section>"
      ].join("")
    },
    {
      id:"fold",
      label:"Fold",
      group:"Text",
      themeStyleId:"littleh-long-journal",
      html:[
        '<details class="fold block">',
        "<summary>展开查看补充内容</summary>",
        '<div class="body"><p>把较长但仍值得保留的细节放在这里。</p></div>',
        "</details>"
      ].join("")
    },
    {
      id:"capsule",
      label:"Capsule",
      group:"Memory",
      themeStyleId:"littleh-long-journal",
      html:[
        '<section class="block capsule">',
        '<div class="h">写给以后的自己</div>',
        "<p>如果以后再读到这里，我希望你已经……</p>",
        '<span class="to">—— 日期</span>',
        "</section>"
      ].join("")
    },
    {
      id:"stats",
      label:"Stats",
      group:"Journey",
      themeStyleId:"littleh-travel-story",
      html:[
        '<section class="block stats">',
        '<div class="st"><div class="n">12<u>km</u></div><div class="l">里程</div></div>',
        '<div class="st"><div class="n">2<u>h</u></div><div class="l">用时</div></div>',
        '<div class="st"><div class="n">1<u>次</u></div><div class="l">出发</div></div>',
        "</section>"
      ].join("")
    },
    {
      id:"trip",
      label:"Trip",
      group:"Journey",
      themeStyleId:"littleh-travel-story",
      html:[
        '<div class="trip">',
        '<div class="t"><div class="v">1<u>天</u></div><div class="k">DAYS</div></div>',
        '<div class="t"><div class="v">24<u>km</u></div><div class="k">DISTANCE</div></div>',
        '<div class="t"><div class="v">3<u>站</u></div><div class="k">STOPS</div></div>',
        '<div class="t"><div class="v">2<u>人</u></div><div class="k">RIDERS</div></div>',
        "</div>"
      ].join("")
    }
  ];
  function trimLittlehTemplateChrome(html){
    var source=String(html||"");
    if(typeof DOMParser==="function"){
      var doc=new DOMParser().parseFromString(source,"text/html");
      var page=doc.querySelector(".xy-littleh-page");
      if(page){
        var wrap=page.querySelector(".wrap")||page;
        Array.prototype.slice.call(wrap.children).forEach(function(node){
          if(node.matches(".sign,.foot,footer.sign"))node.remove();
        });
        while(
          wrap.lastElementChild&&
          wrap.lastElementChild.classList.contains("divider")
        ){
          wrap.lastElementChild.remove();
        }
        return doc.body.innerHTML;
      }
    }
    return source
      .replace(
        /<div class="divider"[^>]*>[\s\S]*?<\/div>\s*(?=<footer\b[^>]*class="sign")/i,
        ""
      )
      .replace(
        /<footer\b[^>]*class="sign"[^>]*>[\s\S]*?<\/footer>/i,
        ""
      )
      .replace(/<div class="foot"[^>]*>[\s\S]*?<\/div>/i,"");
  }
  var littlehPages=window.XiaoyingLittleHPageTemplates;
  if(littlehPages&&littlehPages.templates){
    ["long-journal","travel-story"].forEach(function(id){
      var source=littlehPages.templates[id];
      var target=TEMPLATES.find(function(template){
        return template.id===id;
      });
      if(!source||!target)return;
      target.html=trimLittlehTemplateChrome(source.html);
      target.fullPageCss=source.fullPageCss;
      target.pageStyleId=source.pageStyleId;
      target.pageTemplate=true;
    });
  }
  var APP_PAGE_MEDIA_CSS=
    "\n.app-page .app-photo{overflow:hidden}"+
    "\n.app-page .app-photo img,.app-page .app-photo video,"+
    ".app-page .sdb-photo-frame img{"+
    "display:block;width:100%;height:100%;min-height:inherit;"+
    "object-fit:cover;border-radius:inherit}";
  var appPages=window.XiaoyingAppPageTemplates;
  if(appPages&&appPages.templates){
    Object.keys(appPages.templates).forEach(function(id){
      var template=appPages.templates[id];
      if(id==="sakura-daybook")return;
      if(TEMPLATES.some(function(item){return item.id===id;}))return;
      TEMPLATES.push({
        id:id,
        label:template.label,
        html:template.html,
        fullPageCss:template.fullPageCss+APP_PAGE_MEDIA_CSS,
        pageStyleId:template.pageStyleId,
        pageTemplate:true
      });
    });
  }
  if(window.XiaoyingFusedTemplate){
    TEMPLATES.push({
      id:"fused-journal",
      label:"Long Story",
      pageStyleId:"fused-journal",
      pageTemplate:true,
      html:window.XiaoyingFusedTemplate.blankHtml({}),
      fullPageCss:window.XiaoyingFusedTemplate.pageCss()
    });
  }
  if(window.XiaoyingSakuraFusionV2){
    TEMPLATES.push({
      id:"sakura-fusion-v2",
      label:"Sakura Fusion v2",
      pageStyleId:"sakura-fusion-v2",
      pageTemplate:true,
      html:window.XiaoyingSakuraFusionV2.blankHtml({}),
      fullPageCss:window.XiaoyingSakuraFusionV2.pageCss()
    });
  }
  if(appPages&&appPages.templates&&appPages.templates["sakura-daybook"]){
    var daybookPage=appPages.templates["sakura-daybook"];
    TEMPLATES.push({
      id:"sakura-daybook",
      label:daybookPage.label,
      pageStyleId:daybookPage.pageStyleId,
      pageTemplate:true,
      html:daybookPage.html,
      fullPageCss:daybookPage.fullPageCss+APP_PAGE_MEDIA_CSS
    });
  }

  var MODULE_ICONS={
    title:'<path d="M5 6h14M12 6v13"></path><path d="M8 19h8"></path>',
    meta:'<path d="M4 7h10l6 5-6 5H4z"></path><path d="M8 12h5"></path>',
    lead:'<path d="M6 7h12"></path><path d="M6 12h9"></path><path d="M6 17h6"></path>',
    section:'<path d="M5 6h14"></path><path d="M5 12h14"></path><path d="M5 18h8"></path>',
    subhead:'<path d="M7 7h12"></path><path d="M7 13h9"></path>',
    paragraph:'<path d="M5 7h14M5 12h14M5 17h10"></path>',
    closing:'<path d="M6 5v14"></path><path d="m10 9 5 3-5 3"></path>',
    signature:'<path d="M4 17c4 0 5-9 9-9 3 0 2 7 5 7"></path><path d="M5 20h14"></path>',
    quote:'<path d="M6 8h4v4H7c0 2 1 3 3 4"></path><path d="M14 8h4v4h-3c0 2 1 3 3 4"></path>',
    highlight:'<path d="m5 16 3-3 5 5-3 3z"></path><path d="m12 13 5-8 3 3-8 5"></path>',
    callout:'<path d="M5 5h14v11H9l-4 4z"></path><path d="M9 9h6M9 12h4"></path>',
    tip:'<path d="M9 18h6"></path><path d="M10 21h4"></path><path d="M8 14a5 5 0 1 1 8 0c-1 1-1 2-2 3h-4c-1-1-1-2-2-3z"></path>',
    warning:'<path d="m12 4 9 16H3z"></path><path d="M12 9v5M12 17h.01"></path>',
    'small-note':'<path d="M6 4h12v16H6z"></path><path d="M9 8h6M9 12h6M9 16h3"></path>',
    divider:'<path d="M4 12h16"></path>',
    'end-mark':'<circle cx="6" cy="12" r="1"></circle><circle cx="12" cy="12" r="1"></circle><circle cx="18" cy="12" r="1"></circle>',
    bullets:'<circle cx="6" cy="7" r="1"></circle><circle cx="6" cy="12" r="1"></circle><circle cx="6" cy="17" r="1"></circle><path d="M10 7h9M10 12h9M10 17h9"></path>',
    checklist:'<rect x="4" y="5" width="6" height="6" rx="1"></rect><path d="m5.5 8 1.5 1.5L10 6.5"></path><path d="M13 7h7M13 12h7M13 17h7"></path>',
    steps:'<circle cx="6" cy="6" r="2"></circle><circle cx="6" cy="12" r="2"></circle><circle cx="6" cy="18" r="2"></circle><path d="M10 6h9M10 12h9M10 18h9"></path>',
    numbered:'<path d="M5 6h2v5M5 11h3"></path><path d="M11 7h8M11 12h8M11 17h8"></path>',
    'two-columns':'<rect x="4" y="5" width="16" height="14" rx="1"></rect><path d="M12 5v14"></path>',
    'three-columns':'<rect x="3" y="5" width="18" height="14" rx="1"></rect><path d="M9 5v14M15 5v14"></path>',
    timeline:'<path d="M7 4v16"></path><circle cx="7" cy="7" r="2"></circle><circle cx="7" cy="16" r="2"></circle><path d="M11 7h8M11 16h8"></path>',
    'key-facts':'<path d="M5 6h14M5 12h6M13 12h6M5 18h6M13 18h6"></path>',
    stats:'<path d="M5 19V9M12 19V4M19 19v-7"></path><path d="M3 19h18"></path>',
    comparison:'<path d="M4 7h6M4 17h6M14 7h6M14 17h6"></path><path d="m8 10 2-3 2 3M18 14l-2 3-2-3"></path>',
    reflection:'<path d="M6 4h12v16H6z"></path><path d="M9 8h6M9 12h6M9 16h4"></path><path d="M4 8v8"></path>',
    dialogue:'<path d="M4 5h10v7H8l-4 3z"></path><path d="M10 12h10v7h-4l-3 2v-2h-3z"></path>',
    'memory-photo':'<rect x="4" y="5" width="16" height="13" rx="1"></rect><path d="M7 21h10M4 18h16M8 10h8"></path>',
    takeaways:'<rect x="3" y="6" width="5" height="12" rx="1"></rect><rect x="10" y="6" width="5" height="12" rx="1"></rect><rect x="17" y="6" width="4" height="12" rx="1"></rect>',
    'time-capsule':'<rect x="4" y="7" width="16" height="12" rx="2"></rect><path d="M8 7V4h8v3M8 13h8"></path>',
    relics:'<path d="M5 8h14v12H5z"></path><path d="M8 8V5h8v3M9 13h6"></path>',
    'route-map':'<path d="M4 18c3-8 7-8 10 0s5 1 6-2"></path><circle cx="4" cy="18" r="2"></circle><circle cx="20" cy="16" r="2"></circle>',
    'gear-list':'<path d="M5 6h14v14H5z"></path><path d="M8 6V4h8v2M8 11h8M8 15h5"></path>',
    'vlog-card':'<rect x="3" y="5" width="18" height="14" rx="2"></rect><path d="m10 9 6 3-6 3z"></path>',
    'photo-slot':'<rect x="4" y="5" width="16" height="14" rx="2"></rect><circle cx="9" cy="10" r="1.5"></circle><path d="m6 17 4-4 3 3 2-2 3 3"></path>',
    caption:'<rect x="5" y="5" width="14" height="10" rx="1"></rect><path d="M8 18h8"></path>',
    'photo-pair':'<rect x="3" y="5" width="8" height="14" rx="1"></rect><rect x="13" y="5" width="8" height="14" rx="1"></rect>',
    'video-slot':'<rect x="4" y="5" width="16" height="14" rx="2"></rect><path d="m10 9 6 3-6 3z"></path>',
    'audio-slot':'<path d="M5 10v4M9 7v10M13 5v14M17 9v6M21 11v2"></path>',
    table:'<rect x="4" y="5" width="16" height="14" rx="2"></rect><path d="M4 10h16M10 5v14M16 5v14"></path>',
    code:'<path d="m8 8-4 4 4 4M16 8l4 4-4 4M14 5l-4 14"></path>',
    'link-card':'<path d="M9 15 7 17a3 3 0 0 1-4-4l3-3a3 3 0 0 1 4 0"></path><path d="m15 9 2-2a3 3 0 0 1 4 4l-3 3a3 3 0 0 1-4 0"></path><path d="m8 12 8-8"></path>',
    custom:'<path d="M8 5 4 12l4 7M16 5l4 7-4 7"></path>'
  };

  function modules(){
    return MODULE_GROUPS.reduce(function(result,group){
      group.items.forEach(function(item){
        result.push(Object.assign({group:group.id},item));
      });
      return result;
    },[]);
  }

  function moduleById(id){
    return modules().find(function(item){
      return item.id===String(id||"");
    })||null;
  }

  function pageParts(){
    return PAGE_PARTS.slice();
  }

  function pagePartById(id){
    return PAGE_PARTS.find(function(part){
      return part.id===String(id||"");
    })||null;
  }

  function templateById(id){
    return TEMPLATES.find(function(template){
      return template.id===String(id||"");
    })||TEMPLATES[0];
  }

  function iconForModule(id){
    return MODULE_ICONS[String(id||"")]||MODULE_ICONS.paragraph;
  }

  function insertModule(source,id,start,end){
    var item=moduleById(id);
    if(!item)return null;
    var value=String(source||"");
    var from=Math.max(0,Math.min(Number(start)||0,value.length));
    var to=Math.max(from,Math.min(Number(end)||from,value.length));
    var before=value.slice(0,from);
    var after=value.slice(to);
    var prefix=before&&!/\n\s*$/.test(before)?"\n\n":"";
    var suffix=after&&!/^\s*\n/.test(after)?"\n\n":"";
    var inserted=prefix+item.html+suffix;
    return {
      value:before+inserted+after,
      start:from+prefix.length+item.html.length,
      end:from+prefix.length+item.html.length
    };
  }

  function plainText(value){
    return String(value||"")
      .replace(/<style\b[\s\S]*?<\/style>/gi,"")
      .replace(/<script\b[\s\S]*?<\/script>/gi,"")
      .replace(/<[^>]*>/g," ")
      .replace(/&nbsp;|&#160;/gi," ")
      .replace(/&amp;/gi,"&")
      .replace(/&lt;/gi,"<")
      .replace(/&gt;/gi,">")
      .replace(/\s+/g," ")
      .trim();
  }

  function metadataText(options){
    var source=options||{};
    return [
      source.date,
      source.weather,
      source.mood,
      source.place
    ].map(function(value){return String(value||"").trim()})
      .filter(Boolean)
      .join(" · ");
  }

  function isDateOnlyLine(value){
    var text=plainText(value);
    return /^20\d{2}\s*[.\-·年/]?\s*\d{1,2}\s*[.\-·月/]?\s*\d{1,2}\s*日?$/.test(text);
  }

  function isMetadataLikeLine(value){
    var text=plainText(value);
    if(isDateOnlyLine(text))return true;
    if(
      /^20\d{2}\s*[.\-·年/]?\s*\d{1,2}\s*[.\-·月/]?\s*\d{1,2}\s*日?(?:\s*[·|]\s*.+)?$/
        .test(text)
    )return true;
    return text.length<=90&&
      /^(?:晴|阴|多云|小雨|中雨|大雨|雷雨|雪|雾|霾|风)/.test(text)&&
      /℃/.test(text);
  }

  function extractPageMedia(sourceHtml){
    var media=[];
    var html=String(sourceHtml||"").replace(
      /<img\b[^>]*\bdata-attachment-id\s*=\s*["'][^"']+["'][^>]*>|<video\b[^>]*\bdata-attachment-id\s*=\s*["'][^"']+["'][^>]*>[\s\S]*?<\/video>/gi,
      function(tag){
        media.push({
          kind:/^<video\b/i.test(tag)?"video":"image",
          html:tag,
          alt:String(
            (tag.match(/\balt\s*=\s*["']([^"']*)["']/i)||[])[1]||""
          ).replace(/\s+/g," ").trim()
        });
        return "";
      }
    );
    for(var pass=0;pass<3;pass+=1){
      html=html.replace(
        /<figure\b[^>]*>\s*(?:<figcaption\b[^>]*>[\s\S]*?<\/figcaption>\s*)?<\/figure>/gi,
        ""
      );
    }
    return {html:html,media:media};
  }

  function mediaTagHasAttachment(tag){
    return /\bdata-attachment-id\s*=\s*["'][^"']+["']/i.test(
      String(tag||"")
    );
  }

  function fillTemplateMediaSlots(html,media){
    var result=String(html||"");
    var images=media.filter(function(item){
      return item.kind==="image";
    });
    var videos=media.filter(function(item){
      return item.kind==="video";
    });
    var imageIndex=0;
    function nextImage(){
      return images[imageIndex]&&images[imageIndex++].html||"";
    }
    result=result.replace(
      /(<div\b[^>]*class="[^"]*\bcover-image\b[^"]*"[^>]*>)(?![\s\S]{0,200}<img\b)/i,
      function(open){
        var image=nextImage();
        return image?open+image:open;
      }
    );
    function fillSlot(pattern,openIncluded){
      result=result.replace(
        pattern,
        function(match,open,inner,close){
          if(
            imageIndex>=images.length||
            mediaTagHasAttachment(inner)
          )return match;
          var image=nextImage();
          return open+(openIncluded?inner:"")+image+close;
        }
      );
    }
    fillSlot(
      /(<div\b[^>]*class="[^"]*\bph\b[^"]*"[^>]*>)([\s\S]*?)(<\/div>)/gi,
      false
    );
    fillSlot(
      /(<div\b[^>]*class="[^"]*\bfr\b[^"]*"[^>]*>)([\s\S]*?)(<\/div>)/gi,
      false
    );
    fillSlot(
      /(<div\b[^>]*class="[^"]*\bpic\b[^"]*"[^>]*>)([\s\S]*?)(<\/div>)/gi,
      false
    );
    fillSlot(
      /(<div\b[^>]*class="[^"]*\b(?:dl-photo-frame|sdb-photo-frame|rb-photo|app-photo)\b[^"]*"[^>]*>)([\s\S]*?)(<\/div>)/gi,
      false
    );
    result=result.replace(
      /<p\b[^>]*\bdata-component-role="media-slot"[^>]*>[\s\S]*?<\/p>/gi,
      function(match){
        var image=nextImage();
        return image?'<figure class="photo-big">'+image+"</figure>":match;
      }
    );
    if(imageIndex<images.length){
      var extras=images.slice(imageIndex).map(function(item,index){
        return '<figure class="polaroid"><div class="ph">'+
          item.html+'</div><div class="cap">Photo '+
          (imageIndex+index+1)+"</div></figure>";
      }).join("");
      var extraBlock='<section class="block"><div class="polaroids">'+
        extras+"</div></section>";
      var footerAt=result.search(/<footer\b[^>]*class="[^"]*\bsign\b/i);
      if(footerAt<0)footerAt=result.search(/<div\b[^>]*class="[^"]*\bfoot\b/i);
      result=footerAt>=0
        ?result.slice(0,footerAt)+extraBlock+result.slice(footerAt)
        :result+extraBlock;
    }
    if(videos.length){
      var videoBlock='<section class="block">'+videos.map(function(item){
        return '<figure class="photo-big">'+item.html+"</figure>";
      }).join("")+"</section>";
      var videoAt=result.search(/<footer\b[^>]*class="[^"]*\bsign\b/i);
      if(videoAt<0)videoAt=result.search(/<div\b[^>]*class="[^"]*\bfoot\b/i);
      result=videoAt>=0
        ?result.slice(0,videoAt)+videoBlock+result.slice(videoAt)
        :result+videoBlock;
    }
    if(media.length){
      result=result
        .replace(
          /<figure\b[^>]*class="[^"]*\bpolaroid\b[^"]*"[^>]*>[\s\S]*?<\/figure>/gi,
          function(figure){
            return /<img\b|<video\b/i.test(figure)?figure:"";
          }
        )
        .replace(
          /<div\b[^>]*class="[^"]*\bcell\b[^"]*"[^>]*>[\s\S]*?<\/div>/gi,
          function(cell){
            return /<img\b|<video\b/i.test(cell)?cell:"";
          }
        )
        .replace(
          /<div\b[^>]*class="[^"]*\bfr\b[^"]*"[^>]*>[\s\S]*?<\/div>/gi,
          function(frame){
            return /<img\b|<video\b/i.test(frame)?frame:"";
          }
        );
    }
    return result;
  }

  function templateMediaScaffold(templateId){
    var ids=String(templateId||"")==="travel-story"
      ?["polaroids","filmstrip"]
      :["polaroids","side-story"];
    return ids.map(function(id){
      var part=pagePartById(id);
      return part?part.html:"";
    }).join("");
  }

  function fallbackAdaptedTemplate(sourceHtml,templateId,options){
    var template=templateById(templateId);
    var source=String(sourceHtml||"")
      .replace(/<style\b[\s\S]*?<\/style>/gi,"")
      .replace(/<script\b[\s\S]*?<\/script>/gi,"");
    source=source.replace(
      /<div\b[^>]*\bdata-snippet-html="([^"]+)"[^>]*><\/div>/gi,
      function(_match,encoded){
        try{return decodeURIComponent(encoded)}catch(error){return ""}
      }
    );
    var extracted=extractPageMedia(source);
    source=extracted.html;
    var pageMatch=source.match(
      /<div\b[^>]*\bclass="[^"]*\bxy-littleh-page\b[^"]*"[^>]*>([\s\S]*)/i
    );
    var pageTitle="";
    var pageMeta="";
    var pageLead="";
    if(pageMatch){
      source=pageMatch[1]
        .replace(
          /^\s*<div\b[^>]*\bclass="[^"]*\bwrap\b[^"]*"[^>]*>/i,
          ""
        )
        .replace(/<\/div>\s*<\/div>\s*$/i,"");
      var pageMetaMatch=source.match(
        /<div\b[^>]*\bclass="[^"]*\bmeta\b[^"]*"[^>]*>[\s\S]*?<span\b[^>]*>([\s\S]*?)<\/span>/i
      );
      pageMeta=plainText(pageMetaMatch&&pageMetaMatch[1]);
      var pageTitleMatch=source.match(
        /<header\b[^>]*\bclass="[^"]*\bcover\b[^"]*"[\s\S]*?<h1\b[^>]*>([\s\S]*?)<\/h1>/i
      );
      pageTitle=plainText(pageTitleMatch&&pageTitleMatch[1]);
      var pageLeadMatch=source.match(
        /<header\b[^>]*\bclass="[^"]*\bcover\b[^"]*"[\s\S]*?<p\b[^>]*\bclass="[^"]*\blead\b[^"]*"[^>]*>([\s\S]*?)<\/p>/i
      );
      pageLead=plainText(pageLeadMatch&&pageLeadMatch[1]);
      source=source
        .replace(
          /<header\b[^>]*\bclass="[^"]*\bcover\b[^"]*"[\s\S]*?<\/header>/gi,
          ""
        )
        .replace(/<nav\b[\s\S]*?<\/nav>/gi,"")
        .replace(
          /<footer\b[^>]*\bclass="[^"]*\bsign\b[^"]*"[\s\S]*?<\/footer>/gi,
          ""
        )
        .replace(
          /<div\b[^>]*\bclass="[^"]*\bfoot\b[^"]*"[^>]*>[\s\S]*?<\/div>/gi,
          ""
        )
        .replace(
          /<div\b[^>]*\bclass="[^"]*\bdivider\b[^"]*"[^>]*>[\s\S]*?<\/div>/gi,
          ""
        );
      if(pageLead)source="<p>"+escapeHtml(pageLead)+"</p>"+source;
    }
    var titleMatch=source.match(/<h1\b[^>]*>([\s\S]*?)<\/h1>/i);
    var title=plainText(titleMatch&&titleMatch[1])||pageTitle||
      "未命名随记";
    var metaMatch=source.match(
      /<p\b[^>]*data-component-role="note-meta"[^>]*>([\s\S]*?)<\/p>/i
    );
    var meta=plainText(metaMatch&&metaMatch[1])||pageMeta||
      metadataText(options);
    var body=source
      .replace(/<h1\b[^>]*>[\s\S]*?<\/h1>/i,"")
      .replace(
        /<p\b[^>]*data-component-role="note-meta"[^>]*>[\s\S]*?<\/p>/i,
        ""
      )
      .replace(/<p\b[^>]*>\s*20\d{2}[\s.·年\/-]*\d{1,2}[\s.·月\/-]*\d{1,2}日?\s*<\/p>/gi,"");
    var leadMatch=null;
    body.replace(/<p\b[^>]*>([\s\S]*?)<\/p>/gi,function(match,inner){
      var text=plainText(inner);
      if(
        leadMatch||
        !text||
        isMetadataLikeLine(text)||
        /^contents$/i.test(text)||
        /^[一二三四五六七八九十百\d]+(?:\s*[、.．:：\-]\s*|\s+).+/
          .test(text)
      )return match;
      leadMatch=[match,inner];
      return match;
    });
    var lead=plainText(leadMatch&&leadMatch[1]);
    if(leadMatch)body=body.replace(leadMatch[0],"");
    body=body
      .replace(/<blockquote\b([^>]*)>/gi,function(tag,attrs){
        return /\bclass=/.test(attrs)
          ?tag
          :'<blockquote class="quote"'+attrs+">";
      })
      .replace(/<(ul|ol)\b([^>]*)>/gi,function(tag,name,attrs){
        return /\bclass=/.test(attrs)
          ?tag
          :"<"+name+' class="list"'+attrs+">";
      })
      .replace(
        /<img\b[^>]*data-attachment-id="[^"]+"[^>]*>/gi,
        function(image){
          return image.indexOf("<figure")>=0
            ?image
            :'<figure class="photo-big">'+image+"</figure>";
        }
      )
      .trim();
    var cover=[
      '<header class="cover">',
      '<p class="date">'+escapeHtml(
        String(options&&options.date||meta||title)
      )+"</p>",
      "<h1>"+escapeHtml(title)+"</h1>",
      lead
        ?'<p class="sub lead">'+escapeHtml(lead)+"</p>"
        :"",
      meta
        ?'<div class="meta"><span>'+escapeHtml(meta)+"</span></div>"
        :"",
      "</header>"
    ].join("");
    var content=templateMediaScaffold(templateId)+
      '<section class="block prose">'+body+"</section>";
    var html=template.html
      .replace(/<header class="cover"[\s\S]*?<\/header>/i,cover);
    var coverEnd=html.search(/<\/header>/i);
    var footer=html.search(/<footer class="sign"/i);
    if(coverEnd>=0&&footer>=0){
      coverEnd+=String("</header>").length;
      html=html.slice(0,coverEnd)+content+html.slice(footer);
    }else{
      html=html.replace(/<\/div><\/div>\s*$/,content+"</div></div>");
    }
    return fillTemplateMediaSlots(html,extracted.media);
  }

  function appCleanText(value){
    return String(value||"").replace(/\s+/g," ").trim();
  }

  function appSentenceParts(value){
    var text=appCleanText(value);
    if(!text)return [];
    return (text.match(
      /[^。！？!?；;\n]+(?:[。！？!?；;][”’」』】）)]*)?/g
    )||[])
      .map(appCleanText)
      .filter(Boolean);
  }

  function appNumber(value){
    var source=String(value||"").trim();
    if(/^\d+(?:\.\d+)?$/.test(source))return Number(source);
    var digits={"零":0,"一":1,"二":2,"两":2,"三":3,"四":4,
      "五":5,"六":6,"七":7,"八":8,"九":9};
    var total=0;
    var current=0;
    var matched=false;
    for(var index=0;index<source.length;index+=1){
      var char=source.charAt(index);
      if(Object.prototype.hasOwnProperty.call(digits,char)){
        current=digits[char];
        matched=true;
      }else if(char==="十"){
        total+=(current||1)*10;
        current=0;
        matched=true;
      }else if(char==="百"){
        total+=(current||1)*100;
        current=0;
        matched=true;
      }else{
        return null;
      }
    }
    return matched?total+current:null;
  }

  function appUnique(values){
    var seen={};
    return (values||[]).map(appCleanText).filter(function(value){
      if(!value||seen[value])return false;
      seen[value]=true;
      return true;
    });
  }

  function appTimeLabel(value){
    var text=appCleanText(value);
    var clock=text.match(/\b\d{1,2}[:：]\d{2}\b/);
    if(clock)return clock[0].replace("：",":");
    var period=text.match(/清晨|早上|上午|中午|下午|傍晚|晚上|深夜/);
    return period?period[0]:"";
  }

  function appIsDialogueSentence(value){
    return /[：:]\s*[“"「]/.test(appCleanText(value));
  }

  function appIsBudgetSentence(value){
    return /[¥￥]\s*\d|\d+(?:\.\d+)?\s*(?:元|块)/.test(
      appCleanText(value)
    );
  }

  function appIsStructuredSentence(value){
    var text=appCleanText(value);
    return appIsDialogueSentence(text)||
      appIsBudgetSentence(text)||
      /\d+(?:\.\d+)?\s*(?:km|公里|分钟|min|小时|h)/i.test(text)||
      /头盔|护具|手套|雨衣|补胎|随车工具|热茶|水壶|水杯|饮用水|充电宝|相机|三脚架|背包|保暖层|外套|防晒|证件|现金/.test(
        text
      );
  }

  function appAnalyzeTemplateContent(input){
    var options=input&&input.options||{};
    var summary=appCleanText(input&&input.summary||"");
    var blocks=(input&&input.blocks||[]).map(appCleanText).filter(Boolean);
    var listItems=appUnique(input&&input.listItems||[]);
    var lead=appCleanText(input&&input.lead||"");
    if(!lead&&blocks.length){
      var firstParts=appSentenceParts(blocks[0]);
      if(firstParts.length>1){
        lead=firstParts[0];
        blocks[0]=firstParts.slice(1).join("");
      }else if(blocks.length>1){
        lead=blocks[0];
        blocks=blocks.slice(1);
      }
    }
    var sentences=[];
    blocks.forEach(function(block){
      sentences=sentences.concat(appSentenceParts(block));
    });
    listItems.forEach(function(item){
      sentences=sentences.concat(appSentenceParts(item));
    });
    sentences=appUnique(sentences);
    var analysisSentences=appUnique(
      appSentenceParts(lead).concat(sentences)
    );
    var fullText=[lead].concat(blocks,listItems).filter(Boolean).join(" ");
    var meta=[];
    [
      ["日期",options.date],
      ["天气",options.weather],
      ["心情",options.mood],
      ["地点",options.place]
    ].forEach(function(entry){
      var value=appCleanText(entry[1]);
      if(value)meta.push({key:entry[0],value:value});
    });
    var opening=blocks[0]||"";
    var closingParts=blocks.length>1
      ?appSentenceParts(blocks[blocks.length-1]).filter(function(sentence){
        return !appIsStructuredSentence(sentence);
      })
      :[];
    var closing=closingParts.length
      ?closingParts[closingParts.length-1]
      :"";
    var middleBlocks=blocks.length>2?blocks.slice(1,-1):[];
    var momentBlocks=middleBlocks.slice();
    listItems.forEach(function(item){
      if(momentBlocks.indexOf(item)<0)momentBlocks.push(item);
    });
    var moments=momentBlocks.slice(0,10).map(function(text,index){
      return {
        time:appTimeLabel(text)||"片段 "+(index+1),
        text:text
      };
    });
    var quoteCandidates=sentences.filter(function(sentence){
      if(sentence.length<6||sentence.length>96)return false;
      if(sentence===closing||sentence===opening)return false;
      if(appIsDialogueSentence(sentence))return false;
      return /觉得|明白|后来|其实|没想到|舍不得|希望|记得/.test(sentence);
    });
    var includeQuote=!options.layoutModules||
      options.layoutModules.quote!==false;
    var quote=includeQuote
      ?(appCleanText(input&&input.quote||"")||quoteCandidates[0]||"")
      :"";
    var pointClauses=[];
    sentences.forEach(function(sentence){
      if(
        appIsDialogueSentence(sentence)||
        sentence===opening||
        sentence===closing||
        sentence===quote
      )return;
      sentence.split(/[，,]/).forEach(function(clause){
        var clean=appCleanText(clause);
        if(
          clean.length>=4&&clean.length<=72&&
          clean!==lead&&clean!==opening&&clean!==closing&&
          clean!==quote&&!appIsBudgetSentence(clean)
        )pointClauses.push(clean);
      });
    });
    var points=appUnique(pointClauses).slice(0,3);
    var scenes=middleBlocks.slice(0,4).map(function(text,index){
      return {label:"片段 "+(index+1),text:text};
    });
    var asideCandidates=sentences.filter(function(sentence){
      return sentence!==lead&&sentence!==quote&&
        !appIsDialogueSentence(sentence)&&
        !appIsBudgetSentence(sentence)&&sentence.length<=110;
    });
    var aside=asideCandidates.find(function(sentence){
      return /其实|本来|后来|发现|觉得|明白|舍不得|想起/.test(sentence);
    })||"";
    var detailCandidates=sentences.filter(function(sentence){
      return sentence!==lead&&sentence!==opening&&sentence!==closing&&
        sentence!==quote&&sentence!==aside&&
        !appIsDialogueSentence(sentence)&&
        !appIsBudgetSentence(sentence)&&
        /细节|顺手|顺便|补充|另外|原来|碰巧|恰好|结果|幸好|好在/.test(
          sentence
        );
    });
    var details=detailCandidates.length
      ?detailCandidates[detailCandidates.length-1]
      :"";
    var recall=null;
    for(var sentenceIndex=0;sentenceIndex<sentences.length-1;sentenceIndex+=1){
      var before=sentences[sentenceIndex];
      var after=sentences[sentenceIndex+1];
      if(
        /当时|本来|起初|原以为/.test(before)&&
        /后来|现在|才发现|没想到/.test(after)
      ){
        recall={before:before,after:after};
        break;
      }
    }
    var route=[];
    var from=fullText.match(
      /(?:从|由)([^，。,\s]{1,18}?)(?:出发|动身|启程|上路)/
    );
    if(from&&from[1])route.push(from[1]);
    for(
      var destination of fullText.matchAll(
        /(?:去|到达|抵达|前往|骑往|走到)([^，。,\s]{1,18})/g
      )
    ){
      route.push(destination[1].replace(/^[了趟次一]/,""));
    }
    for(
      var via of fullText.matchAll(
        /(?:途经|经过|沿着|沿(?!途))([^，。,\s]{1,18})/g
      )
    ){
      route.push(via[1]);
    }
    route=appUnique(route).slice(0,6);
    if(
      route.length&&
      /回家|返回|回程|返程/.test(fullText)&&
      route[route.length-1]!=="家"
    ){
      route.push("家");
    }
    if(!route.length&&appCleanText(options.place)){
      route.push(appCleanText(options.place));
    }
    var distanceMatch=fullText.match(
      /(\d+(?:\.\d+)?|[零一二两三四五六七八九十百]+)\s*(?:km|公里)/i
    );
    var distance=distanceMatch?appNumber(distanceMatch[1]):null;
    var stopMatch=fullText.match(
      /(?:停|停留|待)(?:了)?\s*(\d+(?:\.\d+)?|[零一二两三四五六七八九十百]+)\s*(分钟|min|小时|h)/i
    );
    var stopDuration=stopMatch?appNumber(stopMatch[1]):null;
    var stopUnit=stopMatch&&/小时|h/i.test(stopMatch[2])?"h":"min";
    var duration=null;
    var durationUnit="min";
    for(
      var durationMatch of fullText.matchAll(
        /(\d+(?:\.\d+)?|[零一二两三四五六七八九十百]+)\s*(分钟|min(?:ute)?s?|小时|h)/gi
      )
    ){
      var beforeDuration=fullText.slice(
        Math.max(0,durationMatch.index-4),
        durationMatch.index
      );
      if(/停|待|等/.test(beforeDuration))continue;
      duration=appNumber(durationMatch[1]);
      durationUnit=/小时|h/i.test(durationMatch[2])?"h":"min";
      break;
    }
    var riderMatch=fullText.match(
      /(\d+|[一二两三四五六七八九十])\s*(?:人|位|个人)/
    );
    var riders=riderMatch
      ?appNumber(riderMatch[1])
      :(/独自|一个人|独行|单人/.test(fullText)?1:null);
    var metrics=[];
    if(distance!==null){
      metrics.push({value:String(distance),unit:"km"});
    }
    if(duration!==null){
      metrics.push({value:String(duration),unit:durationUnit});
    }
    if(stopDuration!==null){
      metrics.push({value:String(stopDuration),unit:stopUnit});
    }
    if(riders!==null){
      metrics.push({value:String(riders),unit:riders===1?"RIDER":"RIDERS"});
    }
    var conditionWords=[];
    analysisSentences.forEach(function(sentence){
      sentence.split(/[，,]/).forEach(function(clause){
        var clean=appCleanText(clause);
        if(
          clean.length<=28&&
          /风(?:很|较|偏|有点|特别)?[大小强]|有风|无风|微风|大风|侧风|逆风|顺风|阵风|雨|雪|晴|阴|雾|温度|℃|冷|热|路况|路面|结冰|薄冰|湿滑|能见度|堵/.test(
            clean
          )
        ){
          conditionWords.push(clean);
        }
      });
    });
    conditionWords=appUnique(conditionWords).slice(0,4);
    var gearWords=[
      "头盔","护具","手套","雨衣","补胎工具","补胎","随车工具","热茶",
      "水壶","水杯","饮用水","充电宝","相机","三脚架","背包","保暖层","外套",
      "防晒","证件","现金"
    ].filter(function(word){
      return fullText.indexOf(word)>=0;
    }).map(function(word){
      return {
        text:word,
        done:/带了|已戴|戴好|准备好|备好|装了/.test(fullText)
      };
    });
    var budget=[];
    analysisSentences.forEach(function(sentence){
      sentence.split(/[，,；;]/).forEach(function(clause){
        var clean=appCleanText(clause);
        var amount=clean.match(
          /[¥￥]\s*(\d+(?:\.\d+)?)|(\d+(?:\.\d+)?)\s*(?:元|块)/
        );
        if(!amount)return;
        var value=Number(amount[1]||amount[2]);
        var label=appCleanText(
          clean
            .replace(/[¥￥]?\s*\d+(?:\.\d+)?\s*(?:元|块)?/,"")
            .replace(/(?:花了|花|用了|花费|价格)/g,"")
        ).replace(/[。！？!?；;，,]+$/g,"")||"花费";
        budget.push({label:label,value:value});
      });
    });
    budget=budget.slice(0,6);
    var dialogue=[];
    for(
      var line of fullText.matchAll(
        /([我你他她它A-Za-z\u4e00-\u9fa5]{1,8})[：:]\s*[“"「]([^”"」]+)[”"」]/g
      )
    ){
      dialogue.push({
        who:appCleanText(line[1].replace(/说$/,"")),
        text:line[2]
      });
      if(dialogue.length>=4)break;
    }
    var imperative=listItems.slice();
    sentences.forEach(function(sentence){
      if(
        imperative.length<5&&
        /^(?:先|再|然后|最后|记得|别忘了|准备|带上|要)/.test(sentence)
      ){
        imperative.push(sentence);
      }
    });
    imperative=appUnique(imperative).slice(0,6);
    var wordMatch=fullText.match(
      /今日词(?:语)?\s*[：:]\s*([^，。,\n]{1,12})(?:[，,：:\s]+([^。\n]+))?/
    );
    var wordCard=wordMatch
      ?{word:appCleanText(wordMatch[1]),meaning:appCleanText(wordMatch[2]||"")}
      :null;
    var warning=analysisSentences.find(function(sentence){
      return /注意|小心|下次|不要|别 |危险|薄冰|结冰|湿滑/.test(sentence);
    })||"";
    var timeEntries=blocks.concat(listItems).map(function(text,index){
      var label=appTimeLabel(text);
      return {time:label||"片段 "+(index+1),text:text,explicitTime:!!label};
    });
    return {
      title:appCleanText(input&&input.title||""),
      lead:lead,
      summary:summary,
      meta:meta,
      opening:opening,
      moments:moments,
      timeEntries:timeEntries,
      sentences:sentences,
      points:points,
      scenes:scenes,
      quote:quote,
      aside:aside,
      details:details,
      recall:recall,
      route:route,
      metrics:metrics,
      conditions:conditionWords,
      gear:gearWords,
      budget:budget,
      dialogue:dialogue,
      list:imperative,
      wordCard:wordCard,
      warning:warning,
      closing:closing,
      media:(input&&input.media||[]).slice(0,6),
      allMedia:(input&&input.media||[]).slice(),
      sourceBlocks:blocks.slice(),
      sourceListItems:listItems.slice(),
      fullText:fullText
    };
  }

  function appMetaItems(data){
    return data.meta.map(function(item){
      return '<li><span class="sdb-meta-key">'+
        escapeHtml(item.key)+'</span><span class="sdb-meta-val">'+
        escapeHtml(item.value)+"</span></li>";
    }).join("");
  }

  function appSentenceKey(value){
    return appCleanText(value).replace(/\s+/g,"");
  }

  function appSentenceUsed(data,value){
    var key=appSentenceKey(value);
    return !!(key&&data&&data.usedSentences&&
      data.usedSentences[key]);
  }

  function appConsumeSentence(data,value){
    var key=appSentenceKey(value);
    if(!key||!data)return false;
    data.usedSentences=data.usedSentences||{};
    if(data.usedSentences[key])return false;
    data.usedSentences[key]=true;
    return true;
  }

  function appEnrichSpecialTemplateData(data,templateId){
    if(!data)return;
    var fullText=data.fullText||"";
    var roadMatch=fullText.match(
      /(?:G|S)\d{2,4}|[\u4e00-\u9fa5]{2,10}(?:公路|大道|环线|隧道)/
    );
    data.roadName=roadMatch?appCleanText(roadMatch[0]):"";
    var bikeMatch=fullText.match(
      /(?:PCX\s*\d+|升仕\s*\d+[A-Za-z]*|Zontes|本田[^，。]{0,16}|ADV\s*\d+|GS\s*\d+|Ninja\s*\d+|[A-Za-z]{2,12}\s*\d{2,4}[A-Za-z]?)/i
    );
    data.bikeName=bikeMatch?appCleanText(bikeMatch[0]):"";
    var gearItems=[];
    (data.sentences||[]).forEach(function(sentence){
      if(!/穿|戴|带|备|护|袜|鞋|头|雨|工具|水|电源|尾包|行李|装备/.test(sentence))return;
      sentence.split(/[，,、；;]|然后|又|还|和/).forEach(function(part){
        var clean=appCleanText(part);
        if(clean.length<2||clean.length>26)return;
        if(!/脚趾套|袜子|护甲|护膝|护腕|护腰|雨裤|神裤|手套|头盔|头套|全盔|靴|鞋|护具|补胎|尾包|热水|水袋|电源|雨衣|装备|备用/.test(clean))return;
        if(/^(换上|有了|即使|这次$)/.test(clean))return;
        gearItems.push(clean);
      });
    });
    data.tourGear=appUnique(gearItems).slice(0,8);
    data.tourStops=(data.sentences||[]).filter(function(sentence){
      return /(\d{1,2}[:：]\d{2})|清晨|早上|上午|中午|下午|傍晚|晚上|深夜/
        .test(sentence);
    }).slice(0,6).map(function(sentence){
      return {
        time:appTimeLabel(sentence)||"",
        text:sentence
      };
    });
    data.tourFuel=(data.sentences||[]).filter(function(sentence){
      return /加油|油价|92#|95#|98#|油箱|续航|油耗/.test(sentence);
    }).slice(0,4);
    data.tourQuote=appCleanText(data.quote||"");
    if(!data.tourQuote){
      var vivid=(data.sentences||[]).filter(function(sentence){
        return sentence.length>=12&&sentence.length<=56&&
          /余晖|雪|风|山|路|火车|光|声|冷|暖|狗|公鸡|麻雀|飞机|安静|忽然|终于|折返/.test(sentence);
      });
      data.tourQuote=vivid[0]||"";
    }
    var coffeeSentences=(data.sentences||[]).filter(function(sentence){
      return /咖啡|拿铁|美式|手冲|冷萃|浓缩|摩卡|卡布|豆|烘焙|研磨|萃取|风味|杯|粉水比|水温|柑橘|坚果|蜂蜜|莓果|花香|果香|酸|甜|苦/.test(sentence);
    });
    data.coffeeClues=coffeeSentences.slice(0,1);
    data.coffeeNotes=appUnique(
      (coffeeSentences.join(" ").match(
        /柑橘|茉莉|蜂蜜|可可|莓果|奶油|坚果|焦糖|巧克力|茶感|花香|果香|酸|甜|苦|醇厚|清爽|明亮/g
      )||[])
    ).slice(0,6);
    var params=[];
    var ratioText=(data.sentences||[]).join(" ");
    var ratioMatch=ratioText.match(/(?:^|[^\d])1\s*[:：]\s*(1\d|2[0-5])\b/);
    if(ratioMatch){
      params.push({value:"1:"+ratioMatch[1],label:"粉水比"});
    }
    (data.sentences||[]).forEach(function(sentence){
      var match;
      var paramPattern=/(\d+(?:\.\d+)?)\s*(g|克|ml|毫升|℃|°C|秒|s|分钟|min)/gi;
      while((match=paramPattern.exec(sentence))&&params.length<6){
        var unit=match[2];
        var label=/g|克/i.test(unit)?"粉量 g":
          (/ml|毫升/i.test(unit)?"注水 mL":
            (/℃|°C/i.test(unit)?"水温 ℃":
              (/秒|s/i.test(unit)?"时间 s":"时间 min")));
        params.push({value:match[1],label:label});
      }
    });
    var paramKeys=appUnique(params.map(function(item){
      return item.value+"|"+item.label;
    }));
    data.coffeeParams=paramKeys.map(function(key){
      var pair=key.split("|");
      return {value:pair[0],label:pair[1]};
    }).slice(0,4);
    var coffeeGear=(data.gear||[]).map(function(item){return item.text;});
    (data.sentences||[]).forEach(function(sentence){
      (sentence.match(/手冲壶|滤杯|电子秤|磨豆机|咖啡机|滤纸|分享壶/g)||[])
        .forEach(function(item){coffeeGear.push(item)});
    });
    data.coffeeGear=appUnique(coffeeGear).slice(0,6);
    data.coffeeBeans=(data.sentences||[]).filter(function(sentence){
      return /豆|烘焙|日晒|水洗|耶加|雪菲|产地|庄园|拼配/.test(sentence)&&
        sentence.length<=72;
    }).slice(0,3);
  }

  function appTemplateStoryHtml(data,templateId){
    var units=Array.isArray(data&&data.sourceUnits)
      ?data.sourceUnits
      :[];
    var html=[];
    units.forEach(function(unit){
      var clean=appCleanText(unit&&unit.text||"");
      if(!clean)return;
      if(unit.type==="heading"){
        html.push("<h3>"+escapeHtml(clean)+"</h3>");
      }else{
        var residual=appSentenceParts(clean).filter(function(sentence){
          return !appSentenceUsed(data,sentence);
        }).join("");
        if(residual)html.push("<p>"+escapeHtml(residual)+"</p>");
      }
    });
    var listItems=(data&&data.sourceListItems||[]).filter(function(item){
      return appCleanText(item)&&!appSentenceUsed(data,item);
    });
    if(listItems.length){
      html.push("<ul>"+listItems.map(function(item){
        return "<li>"+escapeHtml(appCleanText(item))+"</li>";
      }).join("")+"</ul>");
    }
    if(!html.length)return "";
    var attr=templateId==="moto-tour"
      ?'class="mt-story" data-moto-block="story"'
      :'class="cn-story" data-coffee-block="story"';
    return "<section "+attr+">"+html.join("")+"</section>";
  }

  function appTemplateCover(templateId,data){
    if(templateId==="daily-leaf"){
      return '<header class="cover dl-cover" data-daily-leaf-block="cover">'+
        '<p class="dl-kicker">Daily Leaf · 日常一页</p>'+
        '<h1 class="dl-title">'+escapeHtml(data.title)+"</h1>"+
        (data.lead?'<p class="dl-lead">'+escapeHtml(data.lead)+"</p>":"")+
        (data.meta.length?'<ul class="dl-info">'+data.meta.map(function(item){
          return "<li>"+escapeHtml(item.value)+"</li>";
        }).join("")+"</ul>":"")+
        "</header>";
    }
    if(templateId==="roadbook"){
      return '<header class="cover rb-cover" data-roadbook-block="cover">'+
        '<p class="rb-kicker">Roadbook · 路线手帐</p>'+
        '<h1 class="rb-title">'+escapeHtml(data.title)+"</h1>"+
        (data.lead?'<p class="rb-lead">'+escapeHtml(data.lead)+"</p>":"")+
        (data.route.length?'<div class="rb-route">'+data.route.map(function(stop,index){
          return (index?"<i>→</i>":"")+"<span>"+escapeHtml(stop)+"</span>";
        }).join("")+"</div>":"")+
        "</header>";
    }
    if(templateId==="moto-tour"){
      var motoTags=appUnique(
        [data.roadName,data.bikeName]
          .concat(data.meta.map(function(item){return item.value;}))
          .concat((data.conditions||[]).slice(0,1))
      ).filter(Boolean).slice(0,4);
      return '<header class="mt-cover" data-moto-block="cover">'+
        '<p class="mt-kicker">'+
        (data.roadName?'<span class="mt-plate">'+
          escapeHtml(data.roadName)+"</span> ":"")+
        "Moto Tour · 摩旅手记</p>"+
        '<h1 class="mt-title">'+escapeHtml(data.title)+"</h1>"+
        (data.lead?'<p class="mt-lead">'+escapeHtml(data.lead)+"</p>":"")+
        (motoTags.length?'<ul class="mt-tags">'+motoTags.map(function(tag){
          return "<li>"+escapeHtml(tag)+"</li>";
        }).join("")+"</ul>":"")+
        "</header>";
    }
    if(templateId==="coffee-notes"){
      var coffeeInfo=appUnique(
        data.meta.map(function(item){return item.value;})
          .concat((data.coffeeNotes||[]).slice(0,2))
      ).filter(Boolean).slice(0,4);
      return '<header class="cover cn-cover" data-coffee-block="cover">'+
        '<p class="cn-kicker">Coffee Notes · 咖啡手札</p>'+
        '<h1 class="cn-title">'+escapeHtml(data.title)+"</h1>"+
        (data.lead?'<p class="cn-lead">'+escapeHtml(data.lead)+"</p>":"")+
        (coffeeInfo.length?'<ul class="cn-info">'+coffeeInfo.map(function(item){
          return "<li>"+escapeHtml(item)+"</li>";
        }).join("")+"</ul>":"")+
        "</header>";
    }
    return '<header class="cover xy-sakura-daybook__head" data-sakura-daybook-block="head">'+
      '<h1 class="sdb-title">'+escapeHtml(data.title)+"</h1>"+
      (data.lead?'<p class="sdb-lead">'+escapeHtml(data.lead)+"</p>":"")+
      "</header>";
  }

  function appPhotoFrames(data,includeAll){
    var media=includeAll?(data.allMedia||data.media):data.media;
    return (media||[]).filter(function(item){
      return item.kind==="image";
    }).map(function(item,index){
      return {
        index:index,
        caption:appCleanText(item.alt||"")
      };
    });
  }

  function appTemplateModulePreferred(type){
    var intelligence=window.XiaoyingDesignIntelligence;
    var id=String(type||"").trim().toLowerCase();
    if(
      !id||
      !intelligence||
      typeof intelligence.preferences!=="function"||
      typeof intelligence.modulePreferenceBias!=="function"
    )return true;
    var prefs=intelligence.preferences();
    if(!prefs.modules||!prefs.modules[id])return true;
    return Number(intelligence.modulePreferenceBias(id,prefs))>-2.49;
  }

  function appTemplateBlock(templateId,type,index,original,data){
    if(!appTemplateModulePreferred(type))return "";
    if(type==="divider"||type==="flower-trio")return original.outerHTML;
    if(templateId==="moto-tour"){
      var photoFrames=appPhotoFrames(data,true);
      if(type==="bike"){
        var bikeLine=(data.sentences||[]).find(function(sentence){
          return (data.bikeName&&sentence.indexOf(data.bikeName)>=0)||
            /摩托|座驾|机车|换乘|坐骑/.test(sentence);
        })||"";
        if(!data.bikeName&&!bikeLine)return "";
        if(bikeLine&&!appConsumeSentence(data,bikeLine))bikeLine="";
        return '<section class="mt-bike" data-moto-block="bike">'+
          '<div class="mt-bike-main"><h3>'+
          escapeHtml(data.bikeName||"今日座驾")+"</h3>"+
          (bikeLine?'<p>'+escapeHtml(bikeLine)+"</p>":"")+
          "</div>"+
          (data.bikeName?'<div class="mt-bike-tag">RIDE</div>':"")+
          "</section>";
      }
      if(type==="odo"){
        if(!data.metrics.length)return "";
        return '<section class="mt-odo" data-moto-block="odo">'+
          data.metrics.slice(0,4).map(function(metric){
            return '<div class="mt-odo-cell"><b>'+
              escapeHtml(metric.value)+"</b><span>"+
              escapeHtml(metric.unit)+"</span></div>";
          }).join("")+"</section>";
      }
      if(type==="route"){
        if(data.route.length<2)return "";
        return '<section class="mt-route" data-moto-block="route">'+
          '<div class="mt-route-line">'+
          data.route.slice(0,6).map(function(stop,stopIndex,list){
            var cls=stopIndex===0?" is-start":
              (stopIndex===list.length-1?" is-end":"");
            return '<span class="mt-node'+cls+'"><i></i><b>'+
              escapeHtml(stop)+"</b></span>";
          }).join("")+"</div></section>";
      }
      if(type==="photos"){
        if(!photoFrames.length)return "";
        return '<section class="mt-photos" data-moto-block="photos">'+
          '<div class="mt-film">'+
          photoFrames.map(function(photo){
            return '<figure class="mt-frame"><div class="app-photo"></div>'+
              (photo.caption?'<figcaption>'+escapeHtml(photo.caption)+
                "</figcaption>":"")+"</figure>";
          }).join("")+"</div></section>";
      }
      if(type==="stops"){
        var tourStops=(data.tourStops||[]).filter(function(stop){
          return stop&&!appSentenceUsed(data,stop.text);
        });
        if(tourStops.length<2)return "";
        tourStops.forEach(function(stop){
          appConsumeSentence(data,stop.text);
        });
        return '<section class="mt-stops" data-moto-block="stops">'+
          tourStops.map(function(stop){
            var text=appCleanText(stop.text);
            if(stop.time&&text.indexOf(stop.time)===0){
              text=text.slice(stop.time.length).replace(/^[，,：:\s]+/,"");
            }
            var parts=appSentenceParts(text);
            var title=parts.shift()||text;
            var detail=parts.join("");
            return '<div class="mt-stop"><i></i><div><b>'+
              escapeHtml(stop.time+" · "+title)+"</b>"+
              (detail?'<span>'+escapeHtml(detail)+"</span>":"")+
              "</div></div>";
          }).join("")+"</section>";
      }
      if(type==="load"){
        if(!data.tourGear||data.tourGear.length<2)return "";
        return '<section class="mt-load" data-moto-block="load">'+
          data.tourGear.map(function(item){
            return '<div class="mt-load-cell"><span class="mt-load-ico">'+
              escapeHtml(item.slice(0,1))+"</span><b>"+
              escapeHtml(item)+"</b></div>";
          }).join("")+"</section>";
      }
      if(type==="fuel"){
        var tourFuel=(data.tourFuel||[]).filter(function(line){
          return !appSentenceUsed(data,line);
        });
        if(!tourFuel.length)return "";
        tourFuel.forEach(function(line){appConsumeSentence(data,line)});
        return '<section class="mt-fuel" data-moto-block="fuel">'+
          '<b class="mt-label">加油与续航</b>'+
          '<div class="mt-fuel-chips">'+
          tourFuel.map(function(line){
            return '<span class="mt-chip">'+escapeHtml(line)+"</span>";
          }).join("")+"</div></section>";
      }
      if(type==="climb"||type==="surface")return "";
      if(type==="quote"){
        var motoQuote=data.tourQuote||data.quote;
        if(!motoQuote)return "";
        if(!appConsumeSentence(data,motoQuote))return "";
        return '<blockquote class="mt-quote" data-moto-block="quote"><p>'+
          escapeHtml(motoQuote)+'</p><span class="from">—— 摘录</span></blockquote>';
      }
      if(type==="details"){
        var motoDetail=data.details||data.aside;
        if(!motoDetail)return "";
        if(!appConsumeSentence(data,motoDetail))return "";
        return '<details class="mt-fold" data-moto-block="details">'+
          "<summary>沿途补充</summary><p>"+
          escapeHtml(motoDetail)+"</p></details>";
      }
      if(type==="closing"){
        var motoClosing=data.closing||"";
        if(!motoClosing)return "";
        if(!appConsumeSentence(data,motoClosing))return "";
        return '<p class="mt-closing" data-moto-block="closing">'+
          escapeHtml(motoClosing)+"</p>";
      }
      return "";
    }
    if(templateId==="coffee-notes"){
      var coffeeFrames=appPhotoFrames(data,true);
      if(type==="pour"){
        var coffeeClues=(data.coffeeClues||[]).filter(function(line){
          return !appSentenceUsed(data,line);
        });
        if(!coffeeClues.length)return "";
        coffeeClues.forEach(function(line){appConsumeSentence(data,line)});
        var method=(coffeeClues.join(" ").match(
          /手冲|拿铁|美式|冷萃|浓缩|摩卡|卡布|咖啡/
        )||["咖啡"])[0];
        return '<section class="cn-pour" data-coffee-block="pour">'+
          '<div class="cn-pour-badge"><b>'+escapeHtml(method)+
          '</b><span>冲煮</span></div>'+
          '<div class="cn-pour-body"><h3>这一杯</h3><p>'+
          escapeHtml(coffeeClues.join(""))+
          "</p></div></section>";
      }
      if(type==="params"){
        if(!data.coffeeParams||!data.coffeeParams.length)return "";
        return '<section class="cn-params" data-coffee-block="params">'+
          data.coffeeParams.map(function(item){
            return '<div class="cn-param"><b>'+escapeHtml(item.value)+
              "</b><span>"+escapeHtml(item.label)+"</span></div>";
          }).join("")+"</section>";
      }
      if(type==="flavour"){
        if(!data.coffeeNotes||!data.coffeeNotes.length)return "";
        return '<section class="cn-wheel" data-coffee-block="flavour">'+
          '<div class="cn-wheel-head"><b>风味笔记</b></div>'+
          '<div class="cn-notes">'+
          data.coffeeNotes.map(function(note){
            return "<span><b>"+escapeHtml(note)+"</b></span>";
          }).join("")+"</div></section>";
      }
      if(type==="photos"){
        if(!coffeeFrames.length)return "";
        if(coffeeFrames.length<=3){
          return '<section class="cn-stickers" data-coffee-block="photos">'+
            coffeeFrames.map(function(photo,photoIndex){
              var cls=photoIndex===0?"cn-sticker-main":
                "cn-sticker-small"+photoIndex;
              return '<figure class="'+cls+'"><div class="app-photo"></div>'+
                (photo.caption?'<figcaption>'+escapeHtml(photo.caption)+
                  "</figcaption>":"")+"</figure>";
            }).join("")+"</section>";
        }
        return '<section class="cn-stickers" data-coffee-block="photos">'+
          '<div class="cn-film">'+coffeeFrames.map(function(photo){
            return '<figure class="cn-frame"><div class="app-photo"></div>'+
              (photo.caption?'<figcaption>'+escapeHtml(photo.caption)+
                "</figcaption>":"")+"</figure>";
          }).join("")+"</div></section>";
      }
      if(type==="cups"){
        var cupLines=(data.sentences||[]).filter(function(sentence){
          return /杯|第一|第二|第三|这次|下次/.test(sentence)&&
            /咖啡|拿铁|美式|手冲|冷萃|浓缩|摩卡|卡布|豆|酸|甜|苦/.test(sentence)&&
            !appSentenceUsed(data,sentence);
        }).slice(0,3);
        if(!cupLines.length)return "";
        cupLines.forEach(function(line){appConsumeSentence(data,line)});
        return '<section class="cn-cups" data-coffee-block="cups">'+
          cupLines.map(function(line,cupIndex){
            return '<div class="cn-cup"><b>杯记 '+(cupIndex+1)+"</b><span>"+
              escapeHtml(line)+"</span></div>";
          }).join("")+"</section>";
      }
      if(type==="beans"){
        var coffeeBeans=(data.coffeeBeans||[]).filter(function(bean){
          return !appSentenceUsed(data,bean);
        });
        if(!coffeeBeans.length)return "";
        coffeeBeans.forEach(function(bean){appConsumeSentence(data,bean)});
        return '<section class="cn-beans" data-coffee-block="beans">'+
          coffeeBeans.map(function(bean){
            return '<div class="cn-bean"><div class="cn-bean-dot">豆</div>'+
              "<div><b>"+escapeHtml(bean)+"</b></div></div>";
          }).join("")+"</section>";
      }
      if(type==="aside"){
        var coffeeAside=data.aside||data.details;
        if(!coffeeAside)return "";
        if(!appConsumeSentence(data,coffeeAside))return "";
        return '<section class="cn-aside" data-coffee-block="aside">'+
          "<b>旁注</b><p>"+escapeHtml(coffeeAside)+"</p></section>";
      }
      if(type==="gear"){
        if(!data.coffeeGear||!data.coffeeGear.length)return "";
        return '<section class="cn-gear" data-coffee-block="gear">'+
          data.coffeeGear.map(function(item){
            return '<div class="cn-gear-item is-done"><span>'+
              escapeHtml(item)+"</span></div>";
          }).join("")+"</section>";
      }
      if(type==="quote"){
        var coffeeQuote=data.quote||data.tourQuote;
        if(!coffeeQuote)return "";
        if(!appConsumeSentence(data,coffeeQuote))return "";
        return '<blockquote class="cn-quote" data-coffee-block="quote"><p>'+
          escapeHtml(coffeeQuote)+'</p><span class="from">—— 摘录</span></blockquote>';
      }
      if(type==="details"){
        if(!data.details)return "";
        if(!appConsumeSentence(data,data.details))return "";
        return '<details class="cn-fold" data-coffee-block="details">'+
          "<summary>补充</summary><p>"+escapeHtml(data.details)+"</p></details>";
      }
      if(type==="closing"){
        if(!data.closing)return "";
        if(!appConsumeSentence(data,data.closing))return "";
        return '<p class="cn-closing" data-coffee-block="closing">'+
          escapeHtml(data.closing)+"</p>";
      }
      return "";
    }
    if(templateId==="daily-leaf"){
      if(type==="opening"&&data.opening){
        return '<p class="dl-opening" data-daily-leaf-block="opening">'+
          escapeHtml(data.opening)+"</p>";
      }
      if(type==="moments"&&data.moments.length){
        return '<section class="dl-moments" data-daily-leaf-block="moments">'+
          data.moments.map(function(item){
            return '<div class="dl-moment"><time>'+escapeHtml(item.time)+
              "</time><p>"+escapeHtml(item.text)+"</p></div>";
          }).join("")+"</section>";
      }
      if(type==="photo"&&appPhotoFrames(data).length){
        return appPhotoFrames(data).map(function(photo){
          return '<figure class="dl-photo" data-daily-leaf-block="photo">'+
            '<div class="dl-photo-frame app-photo"></div>'+
            (photo.caption?'<figcaption>'+escapeHtml(photo.caption)+
              "</figcaption>":"")+"</figure>";
        }).join("");
      }
      if(type==="points"){
        var dailyPoints=data.points.slice();
        data.budget.forEach(function(item){
          dailyPoints.push(item.label+" ¥"+item.value);
        });
        dailyPoints=appUnique(dailyPoints).slice(0,5);
        if(!dailyPoints.length)return "";
        return '<section class="dl-points" data-daily-leaf-block="points">'+
          dailyPoints.map(function(point,pointIndex){
            return '<div class="dl-point"><b>'+(pointIndex+1)+"</b><span>"+
              escapeHtml(point)+"</span></div>";
          }).join("")+"</section>";
      }
      if(type==="quote"&&(data.quote||data.dialogue.length)){
        var dailyQuote=data.quote||data.dialogue[0].text;
        return '<blockquote class="dl-quote" data-daily-leaf-block="quote">'+
          escapeHtml(dailyQuote)+"</blockquote>";
      }
      if(type==="word"&&data.wordCard){
        return '<div class="dl-word" data-daily-leaf-block="word"><strong>今日词语 · '+
          escapeHtml(data.wordCard.word)+"</strong>"+
          (data.wordCard.meaning?"<p>"+escapeHtml(data.wordCard.meaning)+"</p>":"")+
          "</div>";
      }
      if(type==="recall"&&data.recall){
        return '<section class="dl-recall" data-daily-leaf-block="recall">'+
          "<div><b>当时</b><p>"+escapeHtml(data.recall.before)+"</p></div>"+
          "<div><b>后来</b><p>"+escapeHtml(data.recall.after)+"</p></div>"+
          "</section>";
      }
      if(type==="details"&&data.details){
        return '<details class="dl-fold" data-daily-leaf-block="details">'+
          "<summary>补充一点</summary><p>"+escapeHtml(data.details)+"</p></details>";
      }
      if(type==="closing"&&data.closing){
        return '<p class="dl-closing" data-daily-leaf-block="closing">'+
          escapeHtml(data.closing)+"</p>";
      }
      return "";
    }
    if(templateId==="roadbook"){
      if(type==="stats"&&data.metrics.length){
        return '<section class="rb-stats" data-roadbook-block="stats">'+
          data.metrics.map(function(metric){
            return '<div class="rb-stat"><b>'+escapeHtml(metric.value)+
              "</b><span>"+escapeHtml(metric.unit)+"</span></div>";
          }).join("")+"</section>";
      }
      var roadbookIntro=data.summary||data.opening;
      if(
        type==="intro"&&
        roadbookIntro&&
        (
          !!data.summary||
          !data.timeEntries.some(function(entry){
            return entry.text.indexOf(roadbookIntro)>=0;
          })
        )
      ){
        return '<p class="rb-intro" data-roadbook-block="intro">'+
          escapeHtml(roadbookIntro)+"</p>";
      }
      if(type==="log"&&data.timeEntries.length){
        return '<section class="rb-log" data-roadbook-block="log">'+
        data.timeEntries.map(function(entry){
            var clauses=entry.text.split(/[，,]/).map(appCleanText).filter(Boolean);
            var title=clauses[0]||entry.text;
            var detail=clauses.slice(1).join("，");
            return '<div class="rb-stop"><time>'+escapeHtml(entry.time)+
              "</time><div><strong>"+escapeHtml(title)+"</strong>"+
              (detail?"<span>"+escapeHtml(detail)+"</span>":"")+
              "</div></div>";
          }).join("")+"</section>";
      }
      if(type==="photos"&&appPhotoFrames(data).length){
        return '<section class="rb-photos" data-roadbook-block="photos">'+
          appPhotoFrames(data).slice(0,3).map(function(){
            return '<div class="rb-photo app-photo"></div>';
          }).join("")+"</section>";
      }
      if(type==="conditions"&&data.conditions.length){
        return '<div class="rb-conditions" data-roadbook-block="conditions">'+
          data.conditions.map(function(condition){
            return "<span>"+escapeHtml(condition)+"</span>";
          }).join("")+"</div>";
      }
      if(type==="gear"&&data.gear.length){
        return '<section class="rb-gear" data-roadbook-block="gear">'+
          data.gear.map(function(item){
            return '<div class="rb-gear-item'+(item.done?" is-done":"")+
              '"><span>'+escapeHtml(item.text)+"</span></div>";
          }).join("")+"</section>";
      }
      if(type==="receipt"&&data.budget.length){
        var total=data.budget.reduce(function(sum,item){
          return sum+Number(item.value||0);
        },0);
        return '<section class="rb-receipt" data-roadbook-block="receipt">'+
          data.budget.map(function(item){
            return '<div class="rb-receipt-row"><span>'+
              escapeHtml(item.label)+"</span><span>¥"+
              escapeHtml(item.value)+"</span></div>";
          }).join("")+
          '<div class="rb-receipt-row"><span>合计</span><span>¥'+
            escapeHtml(total)+"</span></div></section>";
      }
      if(type==="quote"&&data.quote){
        return '<blockquote class="rb-quote" data-roadbook-block="quote">'+
          escapeHtml(data.quote)+"</blockquote>";
      }
      if(type==="warning"&&data.warning){
        return '<div class="rb-warning" data-roadbook-block="warning"><b>留意</b>'+
          escapeHtml(data.warning)+"</div>";
      }
      if(
        type==="closing"&&
        data.closing&&
        !data.timeEntries.some(function(entry){
          return entry.text.indexOf(data.closing)>=0;
        })
      ){
        return '<p class="rb-closing" data-roadbook-block="closing">'+
          escapeHtml(data.closing)+"</p>";
      }
      return "";
    }
    if(type==="meta"&&data.meta.length){
      return '<ul class="sdb-meta" data-sakura-daybook-block="meta">'+
        appMetaItems(data)+"</ul>";
    }
    if(type==="prose"&&data.opening){
      return '<div data-sakura-daybook-block="prose"><p>'+
        escapeHtml(data.opening)+"</p></div>";
    }
    if(type==="scene"&&data.scenes[index]){
      return '<section data-sakura-daybook-block="scene">'+
        '<p class="sdb-scene-label">'+escapeHtml(data.scenes[index].label)+
        "</p><p>"+escapeHtml(data.scenes[index].text)+"</p></section>";
    }
    if(type==="photos"&&appPhotoFrames(data).length){
      return '<ul class="sdb-photos" data-sakura-daybook-block="photos">'+
        appPhotoFrames(data).map(function(photo){
          return '<li class="sdb-photo"><figure>'+
            '<div class="sdb-photo-frame"></div>'+
            (photo.caption?'<figcaption>'+escapeHtml(photo.caption)+
              "</figcaption>":"")+"</figure></li>";
        }).join("")+"</ul>";
    }
    if(type==="aside-brace"&&data.aside){
      return '<div data-sakura-daybook-block="aside-brace">'+
        '<span class="sdb-brace" aria-hidden="true">{</span>'+
        '<p class="sdb-aside-text">'+escapeHtml(data.aside)+"</p></div>";
    }
    if(type==="route"&&data.route.length>=2){
      return '<div data-sakura-daybook-block="route">'+
        data.route.map(function(stop,index){
          return (index?"<i>→</i>":"")+"<span>"+escapeHtml(stop)+"</span>";
        }).join("")+"</div>";
    }
    if(type==="quote"&&data.quote){
      return '<blockquote data-sakura-daybook-block="quote"><p class="sdb-quote-text">「'+
        escapeHtml(data.quote)+"」</p></blockquote>";
    }
    if(type==="dialogue"&&data.dialogue.length){
      return '<ul class="sdb-dialogue" data-sakura-daybook-block="dialogue">'+
        data.dialogue.map(function(line){
          return '<li class="sdb-line"><span class="sdb-who">'+
            escapeHtml(line.who)+'</span><p class="sdb-say">「'+
            escapeHtml(line.text)+"」</p></li>";
        }).join("")+"</ul>";
    }
    if(type==="list"&&data.list.length){
      return '<ul class="sdb-list" data-sakura-daybook-block="list">'+
        data.list.map(function(item){
          return '<li class="sdb-item">'+escapeHtml(item)+"</li>";
        }).join("")+"</ul>";
    }
    if(type==="budget"&&data.budget.length){
      var daybookTotal=data.budget.reduce(function(sum,item){
        return sum+Number(item.value||0);
      },0);
      return '<div data-sakura-daybook-block="budget">'+
        '<div class="sdb-budget-head"><p class="sdb-budget-title">今日花销</p>'+
        '<span class="sdb-budget-total">￥'+escapeHtml(daybookTotal)+"</span></div>"+
        '<ul class="sdb-budget-list">'+data.budget.map(function(item){
          return "<li><span>"+escapeHtml(item.label)+"</span><span>"+
            escapeHtml(item.value)+"</span></li>";
        }).join("")+"</ul></div>";
    }
    if(type==="ticks"&&data.metrics.length){
      return '<ul class="sdb-ticks" data-sakura-daybook-block="ticks">'+
        data.metrics.map(function(metric){
          return '<li class="sdb-tick"><b>'+escapeHtml(metric.value)+"</b> "+
            escapeHtml(metric.unit)+"</li>";
        }).join("")+"</ul>";
    }
    if(type==="details"&&data.details){
      return '<details class="sdb-details" data-sakura-daybook-block="details">'+
        "<summary>补充一点</summary><div class=\"sdb-details-body\"><p>"+
        escapeHtml(data.details)+"</p></div></details>";
    }
    if(type==="points"&&data.points.length){
      return '<div data-sakura-daybook-block="points">'+
        '<span class="sdb-point-lead"><span class="sdb-point-num">'+
        data.points.length+'</span><span class="sdb-point-unit">件小事</span></span>'+
        '<ul class="sdb-points-list">'+data.points.map(function(point){
          return "<li>"+escapeHtml(point)+"</li>";
        }).join("")+"</ul></div>";
    }
    if(type==="closing"&&data.closing){
      return '<div data-sakura-daybook-block="closing"><p class="sdb-closing-text">'+
        escapeHtml(data.closing)+"</p></div>";
    }
    return "";
  }

  function adaptAppPageTemplate(sourceHtml,templateId,options){
    var template=templateById(templateId);
    if(!template)return String(sourceHtml||"");
    var parsed=extractPageMedia(String(sourceHtml||""));
    var sourceDoc=new DOMParser().parseFromString(parsed.html,"text/html");
    var renderedTarget=(
      templateId==="roadbook"&&sourceDoc.querySelector(".app-roadbook")
    )||(
      templateId==="daily-leaf"&&
      sourceDoc.querySelector(".app-daily-leaf")
    )||(
      templateId==="sakura-daybook"&&
      sourceDoc.querySelector(".xy-sakura-daybook")
    )||(
      templateId==="moto-tour"&&
      sourceDoc.querySelector(".app-moto-tour")
    )||(
      templateId==="coffee-notes"&&
      sourceDoc.querySelector(".app-coffee-notes")
    );
    if(renderedTarget)return String(sourceHtml||"");
    var sourceRoot=sourceDoc.querySelector(".xy-littleh-page .wrap")||
      sourceDoc.querySelector(".wrap")||sourceDoc.body;
    var renderedRoadbook=sourceDoc.querySelector(".app-roadbook");
    var renderedDaily=sourceDoc.querySelector(".app-daily-leaf");
    var sourceTitle="";
    var sourceMeta="";
    var sourceLead="";
    var sourceSummary="";
    var sourceQuote="";
    var sourceHeadings=[];
    var sourceUnits=[];
    var blocks=[];
    var listItems=[];
    if(renderedRoadbook){
      sourceTitle=plainText(
        renderedRoadbook.querySelector(".rb-title")&&
        renderedRoadbook.querySelector(".rb-title").textContent
      );
      sourceLead=plainText(
        renderedRoadbook.querySelector(".rb-lead")&&
        renderedRoadbook.querySelector(".rb-lead").textContent
      );
      sourceSummary=plainText(
        renderedRoadbook.querySelector(".rb-intro")&&
        renderedRoadbook.querySelector(".rb-intro").textContent
      );
      sourceQuote=plainText(
        renderedRoadbook.querySelector(".rb-quote")&&
        renderedRoadbook.querySelector(".rb-quote").textContent
      );
      blocks=Array.prototype.slice.call(
        renderedRoadbook.querySelectorAll(".rb-log .rb-stop")
      ).map(function(stop){
        var title=plainText(
          stop.querySelector("strong")&&
          stop.querySelector("strong").textContent
        );
        var detail=plainText(
          stop.querySelector("span")&&
          stop.querySelector("span").textContent
        );
        return title&&detail?title+"，" +detail:(title||detail||
          plainText(stop.textContent));
      }).filter(Boolean);
    }else if(renderedDaily){
      sourceTitle=plainText(
        renderedDaily.querySelector(".dl-title")&&
        renderedDaily.querySelector(".dl-title").textContent
      );
      sourceLead=plainText(
        renderedDaily.querySelector(".dl-lead")&&
        renderedDaily.querySelector(".dl-lead").textContent
      );
      sourceQuote=plainText(
        renderedDaily.querySelector(".dl-quote")&&
        renderedDaily.querySelector(".dl-quote").textContent
      );
      blocks=Array.prototype.slice.call(
        renderedDaily.querySelectorAll(
          ".dl-opening,.dl-moments .dl-moment p,.dl-closing"
        )
      ).map(function(node){
        return plainText(node.textContent);
      }).filter(Boolean);
    }else{
      var sourceTitleNode=sourceRoot.querySelector("h1");
      sourceTitle=plainText(
        sourceTitleNode&&sourceTitleNode.textContent
      )||"未命名随记";
      var sourceMetaNode=sourceRoot.querySelector(
        '[data-component-role="note-meta"]'
      )||sourceRoot.querySelector(".meta");
      sourceMeta=plainText(
        sourceMetaNode&&sourceMetaNode.textContent
      )||metadataText(options);
      var sourceLeadNode=sourceRoot.querySelector(".lead");
      sourceLead=plainText(
        sourceLeadNode&&sourceLeadNode.textContent
      );
      sourceHeadings=Array.prototype.slice.call(
        sourceRoot.querySelectorAll("h2,h3")
      ).map(function(node){
        return plainText(node&&node.textContent);
      }).filter(Boolean);
      var componentRole=function(node){
        return String(
          node&&node.getAttribute&&
          (node.getAttribute("data-component-role")||
            node.getAttribute("data-fused-role")||"")||""
        );
      };
      var generatedRoles={
        summary:true,contents:true,quote:true,highlight:true,
        "contents-item":true,tip:true,steps:true,
        callout:true,closing:true,lead:true
      };
      Array.prototype.slice.call(
        sourceRoot.querySelectorAll(
          "h1,[data-component-role='note-meta'],.lead,header,nav,footer,"+
          ".sign,.theme-toggle,style,script"
        )
      ).forEach(function(node){node.remove()});
      var summaryNode=sourceRoot.querySelector(
        '[data-component-role="summary"],'+
        '[data-fused-role="summary"]'
      );
      sourceSummary=plainText(
        summaryNode&&summaryNode.textContent
      );
      var quoteNode=sourceRoot.querySelector(
        'blockquote[data-component-role="quote"],'+
        '[data-fused-role="quote"]'
      );
      sourceQuote=plainText(
        quoteNode&&quoteNode.textContent
      );
      var sourceNodes=Array.prototype.slice.call(
        sourceRoot.querySelectorAll("h2,h3,p,blockquote")
      ).filter(function(node){
        var componentOwner=node.closest(
          "[data-component-role],[data-fused-role]"
        );
        if(generatedRoles[componentRole(componentOwner)])return false;
        if(node.closest("blockquote")&&node.tagName!=="BLOCKQUOTE")return false;
        if(
          node.tagName!=="BLOCKQUOTE"&&
          node.querySelector("p,h2,h3,blockquote,li")
        )return false;
        return !!plainText(node.textContent);
      });
      if(templateId==="moto-tour"||templateId==="coffee-notes"){
        sourceUnits=sourceNodes.map(function(node){
          return {
            type:/^H[23]$/.test(node.tagName)?"heading":"paragraph",
            text:plainText(node.textContent)
          };
        });
        blocks=sourceNodes.filter(function(node){
          return !/^H[23]$/.test(node.tagName);
        }).map(function(node){return plainText(node.textContent)});
      }else{
        blocks=sourceNodes.map(function(node){
          return plainText(node.textContent);
        });
      }
      listItems=Array.prototype.slice.call(
        sourceRoot.querySelectorAll("li")
      ).filter(function(node){
        return !node.closest("nav,footer")&&
          !node.closest('[data-component-role="contents"]');
      }).map(function(node){return plainText(node.textContent)})
        .filter(Boolean);
      if(!blocks.length){
        var fallbackText=plainText(sourceRoot.textContent);
        if(fallbackText)blocks=[fallbackText];
      }
    }
    var analyzed=appAnalyzeTemplateContent({
      title:sourceTitle,
      lead:sourceLead,
      meta:sourceMeta,
      summary:sourceSummary,
      quote:sourceQuote,
      blocks:blocks,
      listItems:listItems,
      media:parsed.media,
      options:options||{}
    });
    analyzed.sourceHeadings=sourceHeadings;
    analyzed.sourceUnits=sourceUnits;
    analyzed.usedSentences={};
    appEnrichSpecialTemplateData(analyzed,templateId);
    var templateDoc=new DOMParser().parseFromString(
      template.html,
      "text/html"
    );
    var page=templateDoc.querySelector(".xy-littleh-page");
    var cover=page&&page.querySelector(
      "header.cover,header.mt-cover,header.cn-cover"
    );
    var bodyHost=page&&page.querySelector("[data-app-body]");
    if(!page||!cover||!bodyHost)return String(sourceHtml||"");
    var blockAttribute=templateId==="daily-leaf"
      ?"data-daily-leaf-block"
      :(templateId==="roadbook"
        ?"data-roadbook-block"
        :(templateId==="moto-tour"
          ?"data-moto-block"
          :(templateId==="coffee-notes"
            ?"data-coffee-block"
            :"data-sakura-daybook-block")));
    var templateBlocks=Array.prototype.slice.call(bodyHost.children)
      .map(function(node,blockIndex){
        return {
          type:String(node.getAttribute(blockAttribute)||""),
          node:node.cloneNode(true),
          index:blockIndex
        };
      });
    cover.outerHTML=appTemplateCover(templateId,analyzed);
    var blockCounts={};
    bodyHost.innerHTML=templateBlocks.map(function(block){
      var ordinal=Number(blockCounts[block.type]||0);
      blockCounts[block.type]=ordinal+1;
      return appTemplateBlock(
        templateId,
        block.type,
        block.type==="scene"?ordinal:block.index,
        block.node,
        analyzed
      );
    }).join("");
    if(
      (templateId==="moto-tour"||templateId==="coffee-notes")&&
      appTemplateModulePreferred("story")
    ){
      var storyHtml=appTemplateStoryHtml(analyzed,templateId);
      if(storyHtml){
        var storyAnchor=templateId==="moto-tour"
          ?bodyHost.querySelector(
            '[data-moto-block="photos"],[data-moto-block="divider"]'
          )
          :bodyHost.querySelector(
            '[data-coffee-block="photos"],[data-coffee-block="quote"]'
          );
        if(storyAnchor){
          storyAnchor.insertAdjacentHTML("beforebegin",storyHtml);
        }else{
          bodyHost.insertAdjacentHTML("beforeend",storyHtml);
        }
      }
    }
    return fillTemplateMediaSlots(page.outerHTML,parsed.media);
  }

  function appRenderedPageKind(sourceHtml){
    if(typeof DOMParser!=="function")return "";
    var doc=new DOMParser().parseFromString(
      String(sourceHtml||""),
      "text/html"
    );
    if(doc.querySelector(".app-roadbook"))return "roadbook";
    if(doc.querySelector(".app-daily-leaf"))return "daily-leaf";
    if(doc.querySelector(".xy-sakura-daybook"))return "sakura-daybook";
    if(doc.querySelector(".app-moto-tour"))return "moto-tour";
    if(doc.querySelector(".app-coffee-notes"))return "coffee-notes";
    return "";
  }

  function renderedPageTemplateKind(sourceHtml){
    if(typeof DOMParser!=="function")return "";
    var doc=new DOMParser().parseFromString(
      String(sourceHtml||""),
      "text/html"
    );
    var explicitLayout=doc.querySelector("[data-littleh-layout]");
    if(explicitLayout){
      var explicitId=String(
        explicitLayout.getAttribute("data-littleh-layout")||""
      );
      if(explicitId==="long-journal"||explicitId==="travel-story"){
        return explicitId;
      }
    }
    if(doc.querySelector(".xy-sakura-fusion-v2,[data-fusion-v2-page]")){
      return "sakura-fusion-v2";
    }
    if(doc.querySelector(".xy-fused-page,[data-fused-page]")){
      return "fused-journal";
    }
    if(doc.querySelector(".app-moto-tour"))return "moto-tour";
    if(doc.querySelector(".app-coffee-notes"))return "coffee-notes";
    if(doc.querySelector(".app-roadbook"))return "roadbook";
    if(doc.querySelector(".app-daily-leaf"))return "daily-leaf";
    if(doc.querySelector(".xy-sakura-daybook"))return "sakura-daybook";
    if(doc.querySelector(".xy-littleh-page")){
      if(doc.querySelector(".route-card,.filmstrip,.vlog")){
        return "travel-story";
      }
      if(doc.querySelector(".reflect,.dialog,.capsule,.relics")){
        return "long-journal";
      }
      return "rendered-layout";
    }
    return "";
  }

  function appPageToSemanticHtml(sourceHtml){
    var kind=appRenderedPageKind(sourceHtml);
    if(["roadbook","daily-leaf","moto-tour","coffee-notes"].indexOf(kind)<0){
      return String(sourceHtml||"");
    }
    var doc=new DOMParser().parseFromString(
      String(sourceHtml||""),
      "text/html"
    );
    var rootSelector=kind==="roadbook"?".app-roadbook":
      (kind==="daily-leaf"?".app-daily-leaf":
        (kind==="moto-tour"?".app-moto-tour":".app-coffee-notes"));
    var root=doc.querySelector(rootSelector);
    if(!root)return String(sourceHtml||"");
    var output=[];
    var seen={};
    function paragraph(text,role){
      var value=plainText(text);
      var key=value.replace(/\s+/g,"");
      if(!value||seen[key])return;
      seen[key]=true;
      output.push(
        "<p"+(role?' data-component-role="'+role+'"':"")+">"+
        escapeHtml(value)+"</p>"
      );
    }
    function heading(text){
      var value=plainText(text);
      if(!value)return;
      output.push("<h3>"+escapeHtml(value)+"</h3>");
    }
    if(kind==="moto-tour"||kind==="coffee-notes"){
      var isMoto=kind==="moto-tour";
      var titleSelector=isMoto?".mt-title":".cn-title";
      var leadSelector=isMoto?".mt-lead":".cn-lead";
      var title=plainText(
        root.querySelector(titleSelector)&&
        root.querySelector(titleSelector).textContent
      );
      if(title)output.push("<h1>"+escapeHtml(title)+"</h1>");
      var lead=plainText(
        root.querySelector(leadSelector)&&
        root.querySelector(leadSelector).textContent
      );
      paragraph(lead);
      Array.prototype.slice.call(
        root.querySelectorAll(
          isMoto?".mt-story>*":".cn-story>*"
        )
      ).forEach(function(node){
        if(node.tagName==="H3"){
          heading(node.textContent);
        }else if(node.tagName==="UL"){
          Array.prototype.slice.call(node.querySelectorAll("li")).forEach(
            function(item){paragraph(item.textContent)}
          );
        }else{
          paragraph(node.textContent);
        }
      });
      var consumedSelectors=isMoto
        ?[
          ".mt-bike-main p",".mt-stop>div",".mt-fuel .mt-chip",
          ".mt-fold p",".mt-closing"
        ]
        :[
          ".cn-pour-body p",".cn-cup span",".cn-bean b",
          ".cn-aside p",".cn-fold p",".cn-closing"
        ];
      var quoteSelector=isMoto?".mt-quote p":".cn-quote p";
      var quoteNode=root.querySelector(quoteSelector);
      var quoteText=plainText(quoteNode&&quoteNode.textContent);
      consumedSelectors.forEach(function(selector){
        Array.prototype.slice.call(root.querySelectorAll(selector))
          .forEach(function(node){paragraph(node.textContent)});
      });
      if(quoteText&&!output.some(function(item){
        return item.indexOf('data-component-role="quote"')>=0;
      })){
        output.push(
          '<blockquote data-component-role="quote">'+
          escapeHtml(quoteText)+"</blockquote>"
        );
      }
      Array.prototype.slice.call(
        root.querySelectorAll("img,video,audio")
      ).forEach(function(media){
        if(media.closest("header"))return;
        output.push(media.outerHTML);
      });
      return output.length?output.join(""):String(sourceHtml||"");
    }
    var title=plainText(
      root.querySelector(kind==="roadbook"?".rb-title":".dl-title")&&
      root.querySelector(kind==="roadbook"?".rb-title":".dl-title").textContent
    );
    if(title)output.push("<h1>"+escapeHtml(title)+"</h1>");
    var lead=plainText(
      root.querySelector(kind==="roadbook"?".rb-lead":".dl-lead")&&
      root.querySelector(kind==="roadbook"?".rb-lead":".dl-lead").textContent
    );
    paragraph(lead);
    var summary=plainText(
      root.querySelector(kind==="roadbook"?".rb-intro":".dl-opening")&&
      root.querySelector(kind==="roadbook"?".rb-intro":".dl-opening").textContent
    );
    if(kind==="roadbook"){
      paragraph(summary,"summary");
      Array.prototype.slice.call(
        root.querySelectorAll(".rb-log .rb-stop")
      ).forEach(function(stop){
        var stopTitle=plainText(
          stop.querySelector("strong")&&
          stop.querySelector("strong").textContent
        );
        var stopDetail=plainText(
          stop.querySelector("span")&&
          stop.querySelector("span").textContent
        );
        paragraph(
          stopTitle&&stopDetail
            ?stopTitle+"，"+stopDetail
            :(stopTitle||stopDetail||stop.textContent)
        );
      });
    }else{
      if(summary)paragraph(summary);
      Array.prototype.slice.call(
        root.querySelectorAll(".dl-moments .dl-moment p")
      ).forEach(function(node){paragraph(node.textContent)});
      var closing=plainText(
        root.querySelector(".dl-closing")&&
        root.querySelector(".dl-closing").textContent
      );
      if(closing)paragraph(closing);
    }
    var quote=plainText(
      root.querySelector(kind==="roadbook"?".rb-quote":".dl-quote")&&
      root.querySelector(kind==="roadbook"?".rb-quote":".dl-quote").textContent
    );
    if(quote){
      output.push(
        '<blockquote data-component-role="quote">'+
        escapeHtml(quote)+"</blockquote>"
      );
    }
    Array.prototype.slice.call(
      root.querySelectorAll("img,video,audio")
    ).forEach(function(media){
      if(media.closest("header"))return;
      output.push(media.outerHTML);
    });
    return output.length?output.join(""):String(sourceHtml||"");
  }

  function adaptPageTemplate(sourceHtml,templateId,options){
    var template=templateById(templateId);
    if(!template||!template.pageTemplate){
      return String(sourceHtml||"");
    }
    if(
      !plainText(sourceHtml)&&
      !/<(?:img|video|audio|table|figure|hr)\b/i.test(String(sourceHtml||""))&&
      !/\bdata-journal-accessory=/i.test(String(sourceHtml||""))&&
      !/\bdata-snippet-html\b/i.test(String(sourceHtml||""))
    ){
      return template.html;
    }
    var renderedKind=appRenderedPageKind(sourceHtml);
    if(
      (templateId==="long-journal"||templateId==="travel-story")&&
      renderedPageTemplateKind(sourceHtml)===templateId
    ){
      return String(sourceHtml||"");
    }
    if(
      renderedKind&&
      renderedKind!==templateId&&
      (
        renderedKind==="roadbook"||
        renderedKind==="daily-leaf"||
        renderedKind==="moto-tour"||
        renderedKind==="coffee-notes"
      )
    ){
      sourceHtml=appPageToSemanticHtml(sourceHtml);
    }else if(
      /class="[^"]*\b(?:xy-littleh-page|xy-fused-page|xy-sakura-fusion-v2|xy-sakura-daybook)\b|data-fusion-v2-page=/.test(
        String(sourceHtml||"")
      )&&
      window.XiaoyingDesignIntelligence&&
      typeof window.XiaoyingDesignIntelligence.plainFromPage==="function"&&
      renderedPageTemplateKind(sourceHtml)!==templateId
    ){
      sourceHtml=window.XiaoyingDesignIntelligence.plainFromPage(
        sourceHtml
      );
    }
    if(
      templateId==="fused-journal"&&
      window.XiaoyingFusedTemplate
    ){
      return window.XiaoyingFusedTemplate.adapt(
        sourceHtml,
        options||{}
      );
    }
    if(
      templateId==="sakura-fusion-v2"&&
      window.XiaoyingSakuraFusionV2
    ){
      return window.XiaoyingSakuraFusionV2.adapt(
        sourceHtml,
        options||{}
      );
    }
    if(
      templateId==="daily-leaf"||
      templateId==="roadbook"||
      templateId==="sakura-daybook"||
      templateId==="moto-tour"||
      templateId==="coffee-notes"
    ){
      return adaptAppPageTemplate(sourceHtml,templateId,options);
    }
    if(typeof DOMParser==="undefined"){
      return fallbackAdaptedTemplate(sourceHtml,templateId,options);
    }
    var source=String(sourceHtml||"");
    var snippet=source.match(
      /<div\b[^>]*\bdata-snippet-html="([^"]+)"[^>]*><\/div>/i
    );
    if(snippet){
      try{source=decodeURIComponent(snippet[1])}catch(error){}
    }
    var extractedMedia=extractPageMedia(source);
    source=extractedMedia.html;
    var sourceDoc=new DOMParser().parseFromString(source,"text/html");
    var existingPage=sourceDoc.querySelector(".xy-littleh-page");
    var contentRoot=existingPage
      ?(existingPage.querySelector(".wrap")||existingPage)
      :sourceDoc.body;
    var titleNode=existingPage
      ?existingPage.querySelector(".cover h1")
      :null;
    titleNode=titleNode||contentRoot.querySelector("h1");
    var metaNode=contentRoot.querySelector(
      '[data-component-role="note-meta"]'
    )||(
      existingPage&&existingPage.querySelector(".cover .meta")
    );
    var title=String(titleNode&&titleNode.textContent||"").trim();
    if(titleNode&&/[，,、：:]$/.test(title)){
      var titleContinuation=titleNode.nextElementSibling;
      var continuationText=plainText(
        titleContinuation&&titleContinuation.textContent
      );
      if(
        titleContinuation&&
        titleContinuation.matches("p")&&
        continuationText&&
        continuationText.length<=48
      ){
        title+=continuationText;
        titleContinuation.remove();
      }
    }
    title=title||"未命名随记";
    if(titleNode)titleNode.remove();
    var meta=String(metaNode&&metaNode.textContent||"").trim()||
      metadataText(options);
    var coverLeadNode=existingPage
      ?existingPage.querySelector(".cover .lead")
      :null;
    var pageLead=String(
      coverLeadNode&&coverLeadNode.textContent||""
    ).trim();
    var existingTocItems=existingPage
      ?Array.prototype.map.call(
        existingPage.querySelectorAll("nav.toc li"),
        function(item){return plainText(item.textContent)}
      ).filter(Boolean)
      :[];
    var bodySource=sourceDoc.createElement("div");
    bodySource.appendChild(contentRoot.cloneNode(true));
    Array.prototype.slice.call(
      bodySource.querySelectorAll(".xy-littleh-page")
    ).reverse().forEach(function(page){
      var wrap=page.querySelector(".wrap")||page;
      var fragment=sourceDoc.createDocumentFragment();
      Array.prototype.slice.call(wrap.childNodes).forEach(function(node){
        fragment.appendChild(node);
      });
      page.replaceWith(fragment);
    });
    Array.prototype.slice.call(
      bodySource.querySelectorAll(
        "header.cover,nav,footer.sign,.foot,.theme-toggle,style,script"
      )
    ).forEach(function(node){node.remove()});
    Array.prototype.slice.call(
      bodySource.querySelectorAll(
        '[data-component-role="note-meta"]'
      )
    ).forEach(function(node){node.remove()});
    Array.prototype.slice.call(
      bodySource.querySelectorAll(".divider")
    ).forEach(function(node){
      if(node.parentElement===bodySource.firstElementChild){
        node.remove();
      }
    });
    Array.prototype.slice.call(
      bodySource.querySelectorAll("h1")
    ).forEach(function(node){
      if(plainText(node.textContent)===plainText(title))node.remove();
    });
    Array.prototype.slice.call(
      bodySource.querySelectorAll("p")
    ).forEach(function(node){
      var text=plainText(node.textContent);
      if(
        isMetadataLikeLine(text)||
        /^~?Ma(?:\s|$)/.test(text)||
        (
          /^小樱随记(?:\s|$)/.test(text)&&
          /有些事现在不记/.test(text)
        )
      )node.remove();
    });
    Array.prototype.slice.call(
      bodySource.querySelectorAll(
        "section.block.prose,section.block.open,section.open"
      )
    ).forEach(function(section){
      var fragment=sourceDoc.createDocumentFragment();
      Array.prototype.slice.call(section.childNodes).forEach(function(node){
        fragment.appendChild(node);
      });
      section.replaceWith(fragment);
    });
    var leadNode=null;
    var lead=String(pageLead||"").trim();
    if(!lead){
      Array.prototype.some.call(
        bodySource.querySelectorAll("p"),
        function(node){
          var text=plainText(node.textContent);
          if(
            !text||
            node.closest("li,nav,.toc")||
            /^contents$/i.test(text)||
            /^[一二三四五六七八九十百\d]+(?:\s*[、.．:：\-]\s*|\s+).+/
              .test(text)
          )return false;
          leadNode=node;
          return true;
        }
      );
      lead=String(leadNode&&leadNode.textContent||"").trim();
      if(leadNode)leadNode.remove();
    }
    var templateDoc=new DOMParser().parseFromString(
      template.html,
      "text/html"
    );
    var page=templateDoc.querySelector(".xy-littleh-page");
    var wrap=page&&page.querySelector(".wrap");
    var cover=wrap&&wrap.querySelector("header.cover");
    if(!page||!wrap||!cover)return fallbackAdaptedTemplate(
      sourceHtml,
      templateId,
      options
    );
    cover.innerHTML=[
      '<p class="date">'+escapeHtml(
        String(options&&options.date||meta||title)
      )+"</p>",
      "<h1>"+escapeHtml(title)+"</h1>",
      lead
        ?'<p class="sub lead">'+escapeHtml(lead)+"</p>"
        :"",
      meta
        ?'<div class="meta"><span>'+escapeHtml(meta)+"</span></div>"
        :""
    ].join("");
    var nav=wrap.querySelector("nav");
    if(nav)nav.remove();
    var footer=wrap.querySelector("footer.sign");
    var templateMediaNodes=[];
    Array.prototype.slice.call(wrap.children).forEach(function(node){
      if(node===cover||node===footer)return;
      if(
        node.matches&&
        (
          node.matches(
            ".cover-image,.polaroids,.side,.gallery-grid,.filmstrip,.photo-big"
          )||
          node.querySelector(
            ".cover-image,.polaroids,.side,.gallery-grid,.filmstrip,.photo-big"
          )
        )
      ){
        var mediaClone=node.cloneNode(true);
        (function clearDemoText(parent){
          Array.prototype.slice.call(parent.childNodes||[]).forEach(
            function(child){
              if(child.nodeType===3){
                if(String(child.nodeValue||"").trim())child.nodeValue="";
              }else if(child.nodeType===1){
                clearDemoText(child);
              }
            }
          );
        })(mediaClone);
        Array.prototype.slice.call(
          mediaClone.querySelectorAll(".side .txt")
        ).forEach(function(node){node.remove()});
        templateMediaNodes.push(mediaClone);
      }
    });
    Array.prototype.slice.call(wrap.children).forEach(function(node){
      if(node===cover||node===footer)return;
      if(
        node.classList&&
        (
          node.classList.contains("foot")||
          node.classList.contains("divider")
        )
      )return;
      node.remove();
    });
    var bodyRoot=bodySource.firstElementChild;
    var bodyNodes=Array.prototype.slice.call(bodyRoot.childNodes);
    var content=templateDoc.createDocumentFragment();
    var prose=null;
    var proseDropUsed=false;
    var intro=templateDoc.createElement("section");
    intro.className="block open";
    content.appendChild(intro);
    var introParagraphs=0;
    var headingNumber=0;
    function hasContent(node){
      return node&&(
        node.nodeType===1||
        String(node.textContent||"").trim()
      );
    }
    function appendToProse(node){
      if(!prose){
        prose=templateDoc.createElement("section");
        prose.className="block prose"+(proseDropUsed?"":" drop");
        proseDropUsed=true;
        content.appendChild(prose);
      }
      prose.appendChild(templateDoc.importNode(node,true));
    }
    function appendModule(node,className){
      prose=null;
      var section=templateDoc.createElement("section");
      section.className=className||"block";
      section.appendChild(templateDoc.importNode(node,true));
      content.appendChild(section);
    }
    function headingParts(node){
      var text=plainText(node.textContent);
      var number="";
      var rest=text;
      var match=null;
      while(
        (
          match=rest.match(
            /^([一二三四五六七八九十百\d]+)\s*(?:[、.．:：\-]\s*)?/
          )
        )&&
        match[0].length<rest.length
      ){
        number=match[1];
        rest=rest.slice(match[0].length);
      }
      return {
        number:number,
        text:rest||text
      };
    }
    function appendHeading(node){
      prose=null;
      headingNumber+=1;
      var parts=headingParts(node);
      var heading=templateDoc.createElement("h2");
      heading.className="h2";
      var number=templateDoc.createElement("span");
      number.className="num";
      number.textContent=parts.number||String(headingNumber);
      heading.appendChild(number);
      heading.appendChild(templateDoc.createTextNode(parts.text));
      content.appendChild(heading);
    }
    function isHeadingText(value){
      var text=plainText(value);
      return text.length<=80&&
        /^[一二三四五六七八九十百\d]+(?:\s+|[、.．:：\-])\s*.+/
          .test(text);
    }
    var sawToc=false;
    function buildToc(source){
      var toc=templateDoc.createElement("nav");
      toc.className="block toc";
      var title=templateDoc.createElement("div");
      title.className="h";
      title.textContent="Contents";
      var ordered=templateDoc.createElement("ol");
      var items=source&&source.nodeType
        ?Array.prototype.map.call(
          source.querySelectorAll("li"),
          function(item){return plainText(item.textContent)}
        )
        :Array.isArray(source)?source:[];
      items.forEach(
        function(value){
          var text=plainText(value);
          if(!text)return;
          var row=templateDoc.createElement("li");
          row.textContent=text;
          ordered.appendChild(row);
        }
      );
      if(!ordered.children.length)return;
      sawToc=true;
      toc.appendChild(title);
      toc.appendChild(ordered);
      content.insertBefore(toc,intro);
    }
    for(var bodyIndex=0;bodyIndex<bodyNodes.length;bodyIndex+=1){
      var node=bodyNodes[bodyIndex];
      if(node.nodeType===1&&!node.parentNode)continue;
      if(!hasContent(node))continue;
      if(node.nodeType!==1){
        appendToProse(node);
        continue;
      }
      var text=plainText(node.textContent);
      if(
        /^contents$/i.test(text)&&
        node.nextElementSibling&&
        node.nextElementSibling.matches("ol,ul")
      ){
        buildToc(node.nextElementSibling);
        node.nextElementSibling.remove();
        continue;
      }
      if(
        node.matches("ul,ol")&&
        String(node.getAttribute("data-component-role")||"")==="contents"
      ){
        buildToc(node);
        continue;
      }
      if(
        node.matches("h2,h3")||
        (
          node.matches("p")&&
          text.length<=80&&
          isHeadingText(text)
        )
      ){
        appendHeading(node);
        continue;
      }
      if(node.matches("blockquote")){
        prose=null;
        var quote=templateDoc.importNode(node,true);
        quote.classList.add("quote");
        var quoteBlock=templateDoc.createElement("section");
        quoteBlock.className="block";
        quoteBlock.appendChild(quote);
        content.appendChild(quoteBlock);
        continue;
      }
      if(node.matches("ul,ol")){
        prose=null;
        var list=templateDoc.importNode(node,true);
        list.classList.add("list");
        var listBlock=templateDoc.createElement("section");
        listBlock.className="block";
        listBlock.appendChild(list);
        content.appendChild(listBlock);
        continue;
      }
      if(
        node.matches("figure,img,video")||
        (
          node.querySelector&&
          node.querySelector("img[data-attachment-id],video")
        )
      ){
        appendModule(node,"block");
        continue;
      }
      if(node.matches("section")){
        prose=null;
        content.appendChild(templateDoc.importNode(node,true));
        continue;
      }
      if(node.matches("p")&&introParagraphs<2&&!prose){
        intro.appendChild(templateDoc.importNode(node,true));
        introParagraphs+=1;
        continue;
      }
      appendToProse(node);
    }
    if(!sawToc&&existingTocItems.length){
      buildToc(existingTocItems);
    }
    if(!intro.querySelector("p"))content.removeChild(intro);
    var mediaAnchor=intro.parentNode
      ?intro.nextSibling
      :content.firstChild;
    templateMediaNodes.forEach(function(node){
      content.insertBefore(
        templateDoc.importNode(node,true),
        mediaAnchor
      );
    });
    Array.prototype.slice.call(
      content.querySelectorAll("section.prose")
    ).forEach(function(section){
      if(
        !plainText(section.textContent)&&
        !section.querySelector("img,video,figure")
      )section.remove();
    });
    Array.prototype.forEach.call(
      content.querySelectorAll("img[data-attachment-id]"),
      function(image){
        if(image.closest("figure"))return;
        var figure=templateDoc.createElement("figure");
        figure.className="photo-big";
        image.parentNode.insertBefore(figure,image);
        figure.appendChild(image);
      }
    );
    if(footer){
      var footerDate=footer.querySelector(".date");
      if(footerDate)footerDate.textContent=String(
        options&&options.date||meta||""
      );
      var marker=Array.prototype.find.call(
        wrap.children,
        function(node){
          return node.classList.contains("divider");
        }
      );
      wrap.insertBefore(content,marker||footer);
    }else{
      wrap.appendChild(content);
    }
    if(page&&(templateId==="long-journal"||templateId==="travel-story")){
      page.setAttribute("data-littleh-layout",templateId);
    }
    return fillTemplateMediaSlots(page.outerHTML,extractedMedia.media);
  }

  function starter(options){
    var source=options||{};
    var html=templateById("diary").html;
    var meta=[
      source.date,
      source.weather,
      source.mood,
      source.place
    ].map(function(value){return String(value||"").trim()})
      .filter(Boolean)
      .join(" · ");
    return meta
      ?html.replace(
        '<p data-component-role="note-meta">日期 · 天气 · 心情 · 地点</p>',
        '<p data-component-role="note-meta">'+escapeHtml(meta)+"</p>"
      )
      :html;
  }

  function recommendTemplate(sourceHtml){
    var html=String(sourceHtml||"");
    var text=plainText(html);
    if(/咖啡|拿铁|美式|手冲|冷萃|浓缩|摩卡|卡布|咖啡豆|烘焙|萃取/.test(text)){
      return {
        id:"coffee-notes",
        reason:"咖啡、冲煮或风味记录明确"
      };
    }
    if(/摩托|摩旅|机车|油箱|换挡|油门|发动机|排量|ADV\b|GS\b|PCX|升仕|Ninja/i.test(text)){
      return {
        id:"moto-tour",
        reason:"摩托旅程、车辆与路况信息明确"
      };
    }
    var routeScore=[
      /(?:\bkm\b|公里|里程|min\b|小时)/i,
      /(?:出发|返程|路线|途经|骑行|摩旅|徒步|旅程)/,
      /(?:起点|终点|停留|到达)/
    ].filter(function(pattern){return pattern.test(text)}).length;
    if(routeScore>=2){
      return {
        id:"roadbook",
        reason:"路线、里程和过程信息明确"
      };
    }
    var mediaCount=(html.match(/<(?:img|video)\b/gi)||[]).length;
    return {
      id:"daily-leaf",
      reason:text.length>=900||mediaCount>=3
        ?"长文与媒体适合完整日常页面"
        :"使用紧凑的完整日常版式"
    };
  }

  function escapeHtml(value){
    return String(value||"")
      .replace(/&/g,"&amp;")
      .replace(/</g,"&lt;")
      .replace(/>/g,"&gt;")
      .replace(/"/g,"&quot;")
      .replace(/'/g,"&#39;");
  }

  window.XiaoyingNoteCanvas={
    groups:MODULE_GROUPS,
    templates:TEMPLATES,
    templateList:function(){return TEMPLATES.slice();},
    recommendTemplate:recommendTemplate,
    modules:modules,
    moduleById:moduleById,
    pageParts:pageParts,
    pagePartById:pagePartById,
    templateById:templateById,
    iconForModule:iconForModule,
    insertModule:insertModule,
    adaptPageTemplate:adaptPageTemplate,
    analyzeAppTemplate:appAnalyzeTemplateContent,
    starter:starter
  };
})();
