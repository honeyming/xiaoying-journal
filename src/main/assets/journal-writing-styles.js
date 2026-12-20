(function(){
  "use strict";

  var STYLES=Object.freeze([
    Object.freeze({
      id:"natural",
      label:"Natural",
      name:"自然顺稿",
      instruction:"只处理冗余、病句、拗口搭配和断裂节奏，保留原有口语程度、句长习惯与情绪强度。不要刻意增加形容词、幽默、哲理或文学腔。"
    }),
    Object.freeze({
      id:"tender",
      label:"Gentle",
      name:"温柔细腻",
      instruction:"把语气写得更温柔、细腻，让原文明示或自然隐含的环境、动作、感官与情绪余韵更可触。克制含蓄，不煽情、不堆排比和形容词，不虚构细节。"
    }),
    Object.freeze({
      id:"playful",
      label:"Playful",
      name:"俏皮一点",
      instruction:"加入少量轻盈、自然的幽默、灵动措辞或俏皮节拍，让文字有笑意但不油滑。不要网络烂梗、表情堆砌或强行抖机灵，不消解原文认真和脆弱的时刻。"
    }),
    Object.freeze({
      id:"concise",
      label:"Concise",
      name:"克制简洁",
      instruction:"删去重复修饰、空泛解释和拖沓连接，把句子收紧、写短、写利落，同时保留事实、必要限定、语气和节奏变化。简洁不等于电报体或生硬命令。"
    }),
    Object.freeze({
      id:"deepen",
      label:"Deepen",
      name:"深化思考",
      instruction:"从原文已经写出的感悟、选择或变化再向前推一层，点出其中的矛盾、转折或余味。最多增加一处克制的追问或思考，不说教、不空泛上价值，不编造经历。"
    }),
    Object.freeze({
      id:"travel",
      label:"Travel",
      name:"更像游记",
      instruction:"改写成更有行进感的游记：突出移动、路线、地点、天气、环境变化、停留瞬间和沿途观察，让读者感到正在路上。只使用原文已有事实和感受，不虚构景点、见闻或攻略，不写成流水账。"
    }),
    Object.freeze({
      id:"diary",
      label:"Diary",
      name:"更像日记",
      instruction:"改写成更贴近当下的私人日记：保留自然停顿、短句、轻微口语和真实的内心反应、自我对话，让文字有坦率的呼吸感。不要表演私密、矫情或刻意文艺。"
    })
  ]);

  function styleById(id){
    var key=String(id||"");
    for(var index=0;index<STYLES.length;index+=1){
      if(STYLES[index].id===key)return STYLES[index];
    }
    return null;
  }

  function list(){
    return STYLES.map(function(style){
      return {
        id:style.id,
        label:style.label,
        name:style.name,
        instruction:style.instruction
      };
    });
  }

  function prompt(styleId,target){
    var style=styleById(styleId);
    if(!style)return "";
    var scope=target==="selection"
      ?"只润色本轮 selection 对应的文字；未选中的段落、标题和元数据保持原样。"
      :"全文改写并润色这篇文章（rewrite the whole post / polish the whole post）。从开头到结尾检查正文，返回一个或多个 replace_text 操作，不得只改第一段，也不得只给建议或返回原句占位。";
    return scope+" 使用「"+style.name+"」风格："+style.instruction+
      " 必须产生实际字句变化，但保留原意、观点、作者声音、段落信息、人名、地名、日期、时间、数字、单位、引用原话、媒体和模板节点；不得编造经历、对话、地点或数据。"+
      "避免“在这个快节奏的时代/不禁让人/值得一提/流连忘返”等套话、空泛形容词、排比堆砌和 AI 腔。"+
      "返回可审阅的编辑计划，不要解释过程。";
  }

  window.XiaoyingWritingStyles={
    list:list,
    byId:styleById,
    prompt:prompt
  };
})();
