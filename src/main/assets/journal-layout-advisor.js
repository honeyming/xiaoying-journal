(function(){
  "use strict";

  var LABELS = {
    "reading-paper":"CSS Template",
    "fresh-mint":"Fresh Mint",
    "xiaohongshu-card":"Xiaohongshu",
    "peach-pop":"Peach Pop",
    "editorial-rose":"Editorial Rose",
    "graphite-note":"Graphite Note",
    "quiet-book":"Quiet Book",
    "newsprint":"Newsprint"
  };

  function countTag(html, tag){
    var pattern=new RegExp("<"+tag+"(?:\\s|>)", "gi");
    return (String(html||"").match(pattern)||[]).length;
  }

  function textOnly(html){
    return String(html||"")
      .replace(/<(script|style)\b[^>]*>[\s\S]*?<\/\1>/gi," ")
      .replace(/<br\s*\/?>/gi," ")
      .replace(/<[^>]*>/g," ")
      .replace(/&nbsp;/gi," ")
      .replace(/&amp;/gi,"&")
      .replace(/&lt;/gi,"<")
      .replace(/&gt;/gi,">")
      .replace(/\s+/g," ")
      .trim();
  }

  function analyzeHtml(html){
    var text=textOnly(html);
    var h1=countTag(html,"h1");
    var h2=countTag(html,"h2");
    var h3=countTag(html,"h3");
    return {
      characters:Array.from(text).length,
      paragraphs:countTag(html,"p"),
      h1:h1,
      h2:h2,
      h3:h3,
      headings:h1+h2+h3,
      sections:h2+h3,
      quotes:countTag(html,"blockquote"),
      lists:countTag(html,"ul")+countTag(html,"ol"),
      images:countTag(html,"img"),
      videos:countTag(html,"video"),
      links:countTag(html,"a")
    };
  }

  function result(preset, reason, profile){
    return {
      preset:preset,
      label:LABELS[preset]||preset,
      reason:reason,
      profile:profile
    };
  }

  function recommend(profile){
    if(
      !profile||
      (
        profile.characters<8&&
        profile.images===0&&
        profile.videos===0
      )
    ){
      return null;
    }
    if(profile.lists>=2){
      return result("graphite-note","List-heavy note",profile);
    }
    if(profile.quotes>=2&&profile.headings>=2){
      return result("editorial-rose","Quote-led article",profile);
    }
    if(profile.images>=3&&profile.characters<1200){
      return result("xiaohongshu-card","Photo-led short note",profile);
    }
    if(profile.characters>1800&&profile.sections>=3){
      return result("quiet-book","Long structured reading",profile);
    }
    if(profile.headings>4&&profile.characters>900){
      return result("newsprint","Section-heavy article",profile);
    }
    if(profile.images>=1&&profile.characters<500){
      return result("peach-pop","Short photo note",profile);
    }
    if(profile.headings>=2&&profile.characters<900){
      return result("fresh-mint","Short structured note",profile);
    }
    return result("reading-paper","Plain article",profile);
  }

  function recommendHtml(html){
    var profile=analyzeHtml(html);
    return recommend(profile);
  }

  window.XiaoyingArticleLayout=Object.freeze({
    analyzeHtml:analyzeHtml,
    recommend:recommend,
    recommendHtml:recommendHtml
  });
})();
