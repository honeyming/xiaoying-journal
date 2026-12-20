(function(){
  "use strict";

  var NOTE_CSS = [
    '.journal-document[data-theme] {',
    '  --xy-paper: #fbf8f4;',
    '  --xy-paper-soft: #f4eee8;',
    '  --xy-ink: #302a2c;',
    '  --xy-ink-soft: #6e6265;',
    '  --xy-accent: #9f5065;',
    '  --xy-accent-soft: #f5e7eb;',
    '  --xy-line: #e5dadc;',
    '  --xy-code: #312b2d;',
    '  --xy-code-ink: #fffaf7;',
    '  max-width: 46rem;',
    '  margin: 0 auto;',
    '  box-sizing: border-box;',
    '  padding: .9rem clamp(.9rem, 3.4vw, 1.7rem) 5rem;',
    '  border-radius: 14px;',
    '  background: var(--xy-paper);',
    '  color: var(--xy-ink);',
    '  font-family: var(--reading-font-family, "Xiaoying Sans", "Noto Sans SC", sans-serif);',
    '  font-size: calc(var(--reading-base-font-size, 1.0625rem) * var(--reading-font-scale, 1));',
    '  line-height: calc(var(--reading-line-height, 1.72) - .08);',
    '  letter-spacing: var(--reading-letter-spacing, .008em);',
    '  overflow-wrap: anywhere;',
    '}',
    '.journal-document[data-theme] ::selection {',
    '  background: var(--xy-accent-soft);',
    '  color: var(--xy-ink);',
    '}',
    '.journal-document[data-theme] a:focus-visible {',
    '  outline: 2px solid var(--xy-accent);',
    '  outline-offset: 3px;',
    '}',
    '.journal-document[data-theme] .xy-locate-target {',
    '  background: transparent;',
    '  outline: 0;',
    '}',
    '.journal-document[data-theme] h1,',
    '.journal-document[data-theme] h2,',
    '.journal-document[data-theme] h3,',
    '.journal-document[data-theme] h4,',
    '.journal-document[data-theme] h5,',
    '.journal-document[data-theme] h6 {',
    '  color: var(--xy-ink);',
    '  font-family: inherit;',
    '  font-weight: 700;',
    '  margin: 1.15em 0 .42em;',
    '  padding: 0;',
    '  border: 0;',
    '}',
    '.journal-document[data-theme] h1 {',
    '  margin: .08em 0 .24em;',
    '  font-size: clamp(1.72rem, 6.2vw, 2.35rem);',
    '  line-height: 1.2;',
    '  letter-spacing: -.022em;',
    '}',
    '.journal-document[data-theme] h2 {',
    '  font-size: clamp(1.2rem, 4.2vw, 1.45rem);',
    '  line-height: 1.36;',
    '  letter-spacing: -.012em;',
    '}',
    '.journal-document[data-theme] h3 {',
    '  font-size: 1.08rem;',
    '  line-height: 1.46;',
    '}',
    '.journal-document[data-theme] h4 {',
    '  font-size: 1rem;',
    '  line-height: 1.5;',
    '}',
    '.journal-document[data-theme] h5 {',
    '  font-size: .96rem;',
    '  line-height: 1.52;',
    '}',
    '.journal-document[data-theme] h6 {',
    '  color: var(--xy-ink-soft);',
    '  font-size: .9rem;',
    '  line-height: 1.55;',
    '  letter-spacing: .035em;',
    '}',
    '.journal-document[data-theme] p {',
    '  margin: 0 0 var(--paragraph-gap, 10px);',
    '}',
    '.journal-document[data-theme] [data-component-role="note-meta"] {',
    '  margin: 0 0 .85em;',
    '  color: var(--xy-ink-soft);',
    '  font-size: .78rem;',
    '  line-height: 1.55;',
    '  letter-spacing: .075em;',
    '  text-transform: uppercase;',
    '}',
    '.journal-document[data-theme] [data-component-role="lead"] {',
    '  margin: 0 0 .95em;',
    '  color: var(--xy-ink-soft);',
    '  font-family: inherit;',
    '  font-size: 1.02rem;',
    '  line-height: 1.62;',
    '}',
    '.journal-document[data-theme] a {',
    '  color: var(--xy-accent);',
    '  text-decoration: underline;',
    '  text-decoration-color: var(--xy-line);',
    '}',
    '.journal-document[data-theme] strong,',
    '.journal-document[data-theme] b {',
    '  color: var(--xy-ink);',
    '  font-weight: 700;',
    '}',
    '.journal-document[data-theme] em,',
    '.journal-document[data-theme] i {',
    '  color: var(--xy-ink-soft);',
    '  font-style: italic;',
    '}',
    '.journal-document[data-theme] mark {',
    '  padding: .05em .18em;',
    '  border-radius: 3px;',
    '  background: #f4dfaa;',
    '  color: var(--xy-ink);',
    '}',
    '.journal-document[data-theme] small {',
    '  color: var(--xy-ink-soft);',
    '  font-size: .82em;',
    '}',
    '.journal-document[data-theme] sub,',
    '.journal-document[data-theme] sup {',
    '  font-size: .72em;',
    '  line-height: 0;',
    '}',
    '.journal-document[data-theme] abbr[title],',
    '.journal-document[data-theme] dfn {',
    '  text-decoration: underline dotted;',
    '}',
    '.journal-document[data-theme] blockquote {',
    '  margin: 1em 0;',
    '  padding: .78rem .9rem;',
    '  border: 1px solid var(--xy-line);',
    '  border-radius: 12px;',
    '  background: var(--xy-paper-soft);',
    '  color: var(--xy-ink-soft);',
    '  font-family: inherit;',
    '  font-size: .98rem;',
    '  line-height: 1.62;',
    '}',
    '.journal-document[data-theme] blockquote p:last-child {',
    '  margin-bottom: 0;',
    '}',
    '.journal-document[data-theme] blockquote cite,',
    '.journal-document[data-theme] [data-component-role="quote-source"] {',
    '  display: block;',
    '  margin-top: .55em;',
    '  color: var(--xy-ink-soft);',
    '  font-family: inherit;',
    '  font-size: .78rem;',
    '  font-style: normal;',
    '  letter-spacing: .04em;',
    '}',
    '.journal-document[data-theme] q {',
    '}',
    '.journal-document[data-theme] ul,',
    '.journal-document[data-theme] ol {',
    '  margin: .72em 0 .82em;',
    '  padding-left: 1.35em;',
    '}',
    '.journal-document[data-theme] li {',
    '  margin: .24em 0;',
    '  padding-left: .2em;',
    '}',
    '.journal-document[data-theme] li::marker {',
    '  color: var(--xy-accent);',
    '  font-weight: 700;',
    '}',
    '.journal-document[data-theme] dl {',
    '  margin: .9em 0;',
    '}',
    '.journal-document[data-theme] dt {',
    '  margin-top: .8em;',
    '  color: var(--xy-ink);',
    '  font-weight: 700;',
    '}',
    '.journal-document[data-theme] dd {',
    '  margin: .2em 0 .8em 1em;',
    '  color: var(--xy-ink-soft);',
    '}',
    '.journal-document[data-theme] hr {',
    '  width: 3.25rem;',
    '  height: 1px;',
    '  margin: 1.35em auto;',
    '  border: 0;',
    '  background: var(--xy-line);',
    '}',
    '.journal-document[data-theme] code,',
    '.journal-document[data-theme] kbd,',
    '.journal-document[data-theme] samp,',
    '.journal-document[data-theme] var {',
    '  font-family: "JetBrains Mono", "Roboto Mono", monospace;',
    '  font-size: .86em;',
    '}',
    '.journal-document[data-theme] code {',
    '  padding: .12em .34em;',
    '  border-radius: 4px;',
    '  background: var(--xy-paper-soft);',
    '  color: var(--xy-accent);',
    '}',
    '.journal-document[data-theme] kbd {',
    '  padding: .12em .38em;',
    '  border: 1px solid var(--xy-line);',
    '  border-bottom: 2px solid var(--xy-line);',
    '  border-radius: 5px;',
    '  background: #fffdfa;',
    '  color: var(--xy-ink);',
    '}',
    '.journal-document[data-theme] pre {',
    '  margin: 1em 0;',
    '  padding: 1rem;',
    '  border-radius: 10px;',
    '  background: var(--xy-code);',
    '  color: var(--xy-code-ink);',
    '  font-size: .84rem;',
    '  line-height: 1.58;',
    '  overflow: auto;',
    '  white-space: pre;',
    '}',
    '.journal-document[data-theme] pre code {',
    '  padding: 0;',
    '  background: transparent;',
    '  color: inherit;',
    '}',
    '.journal-document[data-theme] table {',
    '  width: 100%;',
    '  margin: 1em 0;',
    '  border: 1px solid var(--xy-line);',
    '  border-collapse: collapse;',
    '  border-radius: 10px;',
    '  font-size: .9rem;',
    '  line-height: 1.55;',
    '  overflow: hidden;',
    '}',
    '.journal-document[data-theme] caption {',
    '  margin-bottom: .55em;',
    '  color: var(--xy-ink-soft);',
    '  font-size: .78rem;',
    '  text-align: left;',
    '}',
    '.journal-document[data-theme] th,',
    '.journal-document[data-theme] td {',
    '  padding: .68em .72em;',
    '  border: 1px solid var(--xy-line);',
    '  text-align: left;',
    '  vertical-align: top;',
    '}',
    '.journal-document[data-theme] th {',
    '  background: var(--xy-paper-soft);',
    '  color: var(--xy-ink);',
    '  font-weight: 700;',
    '}',
    '.journal-document[data-theme] tbody tr:nth-child(even) {',
    '  background: rgba(159, 80, 101, .035);',
    '}',
    '.journal-document[data-theme] figure {',
    '  margin: 1.05em 0;',
    '}',
    '.journal-document[data-theme] figure img,',
    '.journal-document[data-theme] figure video {',
    '  margin: 0;',
    '}',
    '.journal-document[data-theme] figcaption,',
    '.journal-document[data-theme] [data-component-role="caption"] {',
    '  margin-top: .58em;',
    '  color: var(--xy-ink-soft);',
    '  font-size: .76rem;',
    '  line-height: 1.55;',
    '  letter-spacing: .015em;',
    '}',
    '.journal-document[data-theme] img,',
    '.journal-document[data-theme] video {',
    '  display: block;',
    '  width: 100%;',
    '  max-width: 100%;',
    '  height: auto;',
    '  margin: 1.05em 0;',
    '  border-radius: 9px;',
    '  box-sizing: border-box;',
    '}',
    '.journal-document[data-theme] picture {',
    '  display: block;',
    '}',
    '.journal-document[data-theme] audio {',
    '  display: block;',
    '  width: 100%;',
    '  margin: .9em 0;',
    '}',
    '.journal-document[data-theme] details {',
    '  margin: 1em 0;',
    '  padding: .85em 1em;',
    '  border: 1px solid var(--xy-line);',
    '  border-radius: 10px;',
    '  background: rgba(255, 255, 255, .36);',
    '}',
    '.journal-document[data-theme] summary {',
    '  color: var(--xy-ink);',
    '  font-weight: 700;',
    '}',
    '.journal-document[data-theme] details > *:last-child {',
    '  margin-bottom: 0;',
    '}',
    '.journal-document[data-theme] aside,',
    '.journal-document[data-theme] [data-component-role="callout"],',
    '.journal-document[data-theme] [data-component-role="tip"] {',
    '  margin: 1em 0;',
    '  padding: .72rem .85rem;',
    '  border: 1px solid var(--xy-line);',
    '  border-radius: 10px;',
    '  background: var(--xy-accent-soft);',
    '  color: var(--xy-ink);',
    '}',
    '.journal-document[data-theme] [data-component-role="highlight"] {',
    '  margin: 1.05em 0;',
    '  padding: .2em 0 .2em .9em;',
    '  border-left: 1px solid var(--xy-accent);',
    '  color: var(--xy-accent);',
    '  font-family: inherit;',
    '  font-size: 1.02rem;',
    '  font-weight: 700;',
    '  line-height: 1.62;',
    '}',
    '.journal-document[data-theme] [data-component-role="media-slot"] {',
    '  margin: 1em 0 .4em;',
    '  color: var(--xy-ink-soft);',
    '  font-size: .82rem;',
    '  text-align: center;',
    '}',
    '.journal-document[data-theme] [data-component-role="closing"] {',
    '  margin-top: 1.2em;',
    '  color: var(--xy-ink);',
    '  font-family: inherit;',
    '  font-size: 1rem;',
    '  line-height: 1.64;',
    '}',
    '.journal-document[data-theme] [data-component-role="signature"] {',
    '  margin-top: 1.45em;',
    '  color: var(--xy-ink-soft);',
    '  font-size: .78rem;',
    '  letter-spacing: .055em;',
    '  text-align: right;',
    '}',
    '.journal-document[data-theme] .xy-note-columns {',
    '  display: grid;',
    '  grid-template-columns: repeat(2, minmax(0, 1fr));',
    '  gap: 1rem;',
    '  margin: .9em 0;',
    '}',
    '.journal-document[data-theme] .xy-note-columns > * {',
    '  min-width: 0;',
    '}',
    '.journal-document[data-theme] .xy-note-timeline {',
    '  margin: .9em 0;',
    '  padding-left: 1.1em;',
    '  border-left: 1px solid var(--xy-line);',
    '}',
    '.journal-document[data-theme] .xy-note-timeline > * {',
    '  position: relative;',
    '  margin: .5em 0;',
    '}',
    '.journal-document[data-theme] [data-canvas-block] {',
    '  min-width: 0;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="columns"],',
    '.journal-document[data-theme] [data-canvas-block="comparison"] {',
    '  display: grid;',
    '  grid-template-columns: repeat(2, minmax(0, 1fr));',
    '  gap: 1rem;',
    '  margin: .9em 0;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="three-columns"] {',
    '  display: grid;',
    '  grid-template-columns: repeat(3, minmax(0, 1fr));',
    '  gap: .8rem;',
    '  margin: .9em 0;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="column"],',
    '.journal-document[data-theme] [data-canvas-block="comparison-item"],',
    '.journal-document[data-theme] [data-canvas-block="fact"],',
    '.journal-document[data-theme] [data-canvas-block="stat"] {',
    '  padding: .2em 0;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="timeline"] {',
    '  margin: 1em 0;',
    '  padding-left: 1.1em;',
    '  border-left: 1px solid var(--xy-line);',
    '}',
    '.journal-document[data-theme] [data-canvas-block="timeline-item"] {',
    '  margin: .62em 0;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="timeline-item"] strong {',
    '  color: var(--xy-accent);',
    '  font-size: .78rem;',
    '  letter-spacing: .04em;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="timeline-item"] p {',
    '  margin: .22em 0 0;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="reflection"] {',
    '  margin: 1em 0;',
    '  padding: .78rem .9rem;',
    '  border: 0;',
    '  border-left: 3px solid var(--xy-accent);',
    '  background: var(--xy-accent-soft);',
    '  color: var(--xy-ink);',
    '}',
    '.journal-document[data-theme] [data-canvas-block="dialogue"] {',
    '  display: grid;',
    '  gap: .55rem;',
    '  margin: 1em 0;',
    '  padding: .85rem .9rem;',
    '  border: 1px solid var(--xy-line);',
    '  border-radius: 10px;',
    '  background: var(--xy-paper-soft);',
    '}',
    '.journal-document[data-theme] [data-canvas-block="dialogue-line"] {',
    '  display: grid;',
    '  grid-template-columns: 2.8rem minmax(0, 1fr);',
    '  gap: .65rem;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="dialogue-line"] strong {',
    '  color: var(--xy-accent);',
    '  font-size: .82rem;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="dialogue-line"] p {',
    '  margin: 0;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="memory-photo"] {',
    '  margin: 1.15em 0;',
    '  padding: .85rem;',
    '  border: 1px solid var(--xy-line);',
    '  border-radius: 10px;',
    '  background: var(--xy-paper-soft);',
    '}',
    '.journal-document[data-theme] [data-canvas-block="memory-photo"] [data-component-role] {',
    '  margin-left: .15rem;',
    '  margin-right: .15rem;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="takeaways"] {',
    '  display: grid;',
    '  grid-template-columns: repeat(3, minmax(0, 1fr));',
    '  gap: .65rem;',
    '  margin: 1em 0;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="takeaway"] {',
    '  padding: .72rem;',
    '  border-top: 2px solid var(--xy-accent);',
    '  background: var(--xy-paper-soft);',
    '}',
    '.journal-document[data-theme] [data-canvas-block="takeaway"] strong {',
    '  display: block;',
    '  margin-bottom: .35em;',
    '  color: var(--xy-accent);',
    '  font-size: .74rem;',
    '  letter-spacing: .08em;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="takeaway"] p {',
    '  margin: 0;',
    '  font-size: .92em;',
    '  line-height: 1.6;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="time-capsule"] {',
    '  margin: 1.1em 0;',
    '  padding: .9rem 1rem;',
    '  border: 1px dashed var(--xy-accent);',
    '  border-radius: 12px;',
    '  background: transparent;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="relics"] {',
    '  display: grid;',
    '  gap: .55rem;',
    '  margin: 1em 0;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="relic"] {',
    '  display: grid;',
    '  grid-template-columns: minmax(0, 1fr) auto;',
    '  gap: .25rem .8rem;',
    '  padding: .68rem .8rem;',
    '  border-bottom: 1px solid var(--xy-line);',
    '}',
    '.journal-document[data-theme] [data-canvas-block="relic"] p {',
    '  grid-column: 1 / -1;',
    '  margin: 0;',
    '  color: var(--xy-ink-soft);',
    '  font-size: .84rem;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="relic"] span {',
    '  color: var(--xy-accent);',
    '  font-size: .74rem;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="route"] {',
    '  margin: 1em 0;',
    '  padding: .88rem 1rem;',
    '  border: 1px solid var(--xy-line);',
    '  border-radius: 12px;',
    '  background: var(--xy-accent-soft);',
    '}',
    '.journal-document[data-theme] [data-canvas-block="route"] p:first-child {',
    '  margin-bottom: .35em;',
    '  color: var(--xy-accent);',
    '  font-weight: 700;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="route"] p:last-child {',
    '  margin-bottom: 0;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="gear"] {',
    '  display: grid;',
    '  grid-template-columns: repeat(2, minmax(0, 1fr));',
    '  gap: .55rem;',
    '  margin: 1em 0;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="gear-item"] {',
    '  padding: .65rem .75rem;',
    '  border: 1px solid var(--xy-line);',
    '  border-radius: 9px;',
    '  background: var(--xy-paper-soft);',
    '}',
    '.journal-document[data-theme] [data-canvas-block="gear-item"] p {',
    '  margin: .2em 0 0;',
    '  color: var(--xy-ink-soft);',
    '  font-size: .8rem;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="vlog"] {',
    '  margin: 1em 0;',
    '  padding: .85rem;',
    '  border: 1px solid var(--xy-line);',
    '  border-radius: 12px;',
    '  background: var(--xy-paper-soft);',
    '}',
    '.journal-document[data-theme] [data-canvas-block="vlog"] [data-component-role="media-slot"] {',
    '  display: grid;',
    '  place-items: center;',
    '  min-height: 8rem;',
    '  margin: 0 0 .65em;',
    '  border: 1px dashed var(--xy-accent);',
    '  border-radius: 9px;',
    '  color: var(--xy-accent);',
    '  background: var(--xy-accent-soft);',
    '}',
    '.journal-document[data-theme] [data-canvas-block="facts"],',
    '.journal-document[data-theme] [data-canvas-block="stats"] {',
    '  display: grid;',
    '  grid-template-columns: repeat(2, minmax(0, 1fr));',
    '  gap: .8rem;',
    '  margin: .9em 0;',
    '  padding: .58rem 0;',
    '  border-top: 1px solid var(--xy-line);',
    '  border-bottom: 1px solid var(--xy-line);',
    '}',
    '.journal-document[data-theme] [data-canvas-block="stat"] strong {',
    '  display: block;',
    '  color: var(--xy-accent);',
    '  font-family: inherit;',
    '  font-size: 1.55rem;',
    '  line-height: 1.1;',
    '}',
    '.journal-document[data-theme] [data-canvas-block="stat"] p {',
    '  margin: .32em 0 0;',
    '  color: var(--xy-ink-soft);',
    '  font-size: .76rem;',
    '}',
    '.journal-document[data-theme] [data-component-role="checklist"] {',
    '  list-style: none;',
    '  padding-left: 0;',
    '}',
    '.journal-document[data-theme] [data-component-role="checklist"] li {',
    '  padding-left: 1.45em;',
    '  text-indent: -1.45em;',
    '}',
    '.journal-document[data-theme] [data-component-role="checklist"] li::before {',
    '  content: "✓";',
    '  margin-right: .55em;',
    '  color: var(--xy-accent);',
    '  font-weight: 700;',
    '}',
    '.journal-document[data-theme] [data-component-role="steps"] {',
    '  padding-left: 1.45em;',
    '}',
    '.journal-document[data-theme] [data-component-role="steps"] li {',
    '  padding-left: .2em;',
    '  text-indent: 0;',
    '}',
    '.journal-document[data-theme] [data-component-role="steps"] li::marker {',
    '  color: var(--xy-accent);',
    '  font-weight: 700;',
    '}',
    '.journal-document[data-theme] [data-component-role="link-card"] {',
    '  display: block;',
    '  margin: .9em 0;',
    '  padding: .8rem .95rem;',
    '  border: 1px solid var(--xy-line);',
    '  border-radius: 10px;',
    '  text-decoration: none;',
    '}',
    '.journal-document[data-theme] [data-component-role="link-card"] strong {',
    '  display: block;',
    '  margin-bottom: .2em;',
    '  color: var(--xy-ink);',
    '}',
    '.journal-document[data-theme] [data-component-role="link-card"] span {',
    '  color: var(--xy-ink-soft);',
    '  font-size: .78rem;',
    '}',
    '.journal-document[data-theme] [data-component-role="warning"] {',
    '  border-color: var(--xy-accent);',
    '  background: var(--xy-paper-soft);',
    '}',
    '.journal-document[data-theme] [data-component-role="small-note"] {',
    '  color: var(--xy-ink-soft);',
    '  font-size: .8rem;',
    '  line-height: 1.6;',
    '}',
    '.journal-document[data-theme] [data-component-role="end-mark"] {',
    '  margin: 1.25em 0 .2em;',
    '  color: var(--xy-accent);',
    '  font-family: inherit;',
    '  font-size: 1.15rem;',
    '  letter-spacing: .18em;',
    '  text-align: center;',
    '}',
    '.journal-document[data-theme] del {',
    '  color: var(--xy-ink-soft);',
    '}',
    '.journal-document[data-theme] ins {',
    '  background: var(--xy-accent-soft);',
    '  text-decoration: none;',
    '}',
    '.journal-document[data-theme] time {',
    '  color: var(--xy-ink-soft);',
    '}',
    '.journal-document[data-theme] progress,',
    '.journal-document[data-theme] meter {',
    '  width: 100%;',
    '  margin: .7em 0;',
    '}',
    '.journal-document[data-theme] ruby rt {',
    '  color: var(--xy-ink-soft);',
    '  font-size: .62em;',
    '}'
  ].join("\n");

  var DOCUMENT_STYLE = [
    "* { box-sizing: border-box; }",
    '@font-face { font-family: "Xiaoying Sans"; src: url("NotoSansSC-Regular.otf") format("opentype"); font-style: normal; font-weight: 400; font-display: swap; }',
    ':root { --reading-font-family: "Xiaoying Sans", "Noto Sans SC", "PingFang SC", sans-serif; --reading-base-font-size: 20px; --reading-font-scale: 1; --reading-line-height: 1.72; --reading-letter-spacing: 0px; --paragraph-gap: 10px; }',
    "html { background: #f3ede8; }",
    'html { min-height: 100%; overflow-x: hidden; overflow-y: auto; -webkit-overflow-scrolling: touch; overscroll-behavior: contain; }',
    'body { min-height: 100%; margin: 0; padding: clamp(12px, 3vw, 32px); background: #f3ede8; overflow: visible; touch-action: pan-y; }',
    "main { min-height: calc(100vh - 24px); }",
    "@media (max-width: 560px) {",
    "  body { padding: 0; background: #fbf8f4; }",
    "  main { min-height: 100vh; border: 0; border-radius: 0; }",
    "  .journal-document[data-theme] { padding: .9rem .95rem 4.75rem; }",
    "  .journal-document[data-theme] .xy-note-columns { grid-template-columns: 1fr; }",
    '  .journal-document[data-theme] [data-canvas-block="takeaways"],',
    '  .journal-document[data-theme] [data-canvas-block="gear"] { grid-template-columns: 1fr; }',
    "  .journal-document[data-theme] table { display: block; overflow-x: auto; }",
    "}",
    "@media (prefers-reduced-motion: no-preference) {",
    "  main { animation: xy-note-enter both .55s cubic-bezier(.2,.8,.2,1); }",
    "  @keyframes xy-note-enter {",
    "    from { opacity: 0; transform: translateY(8px); }",
    "    to { opacity: 1; transform: none; }",
    "  }",
    "}",
    "@media print {",
    "  html, body { background: #fff; }",
    "  body { padding: 0; }",
    "  main { max-width: none; min-height: 0; border: 0; border-radius: 0; }",
    "  .journal-document[data-theme] a { color: inherit; text-decoration: underline; }",
    "  .journal-document[data-theme] img,",
    "  .journal-document[data-theme] figure,",
    "  .journal-document[data-theme] table { break-inside: avoid; }",
    "}"
  ].join("\n");

  var HERMES_COMPACT_STYLE = [
    '.journal-document[data-theme] .xy-littleh-page:not(.app-page){',
    '--fs-body:calc(var(--reading-base-font-size,20px)*var(--reading-font-scale,1));',
    '--lh-body:var(--reading-line-height,1.68);',
    '--gap-block:calc(var(--paragraph-gap,10px) + 4px);',
    '--font-sans:var(--reading-font-family,"Xiaoying Sans","Noto Sans SC",sans-serif);',
    '--font-serif:var(--reading-font-family,"Xiaoying Sans","Noto Sans SC",sans-serif);',
    '--font-kai:var(--reading-font-family,"Xiaoying Sans","Noto Sans SC",sans-serif);',
    'font-family:var(--reading-font-family,"Xiaoying Sans","Noto Sans SC",sans-serif)!important;',
    'font-size:var(--fs-body)!important;line-height:var(--lh-body)!important}',
    '.journal-document[data-theme] .xy-littleh-page:not(.app-page) .wrap{',
    'padding-top:8px!important;padding-bottom:14px!important;',
    'padding-left:max(10px,var(--xy-page-pad,12px));',
    'padding-right:max(10px,var(--xy-page-pad,12px))}',
    '.journal-document[data-theme] .xy-littleh-page:not(.app-page) .cover{',
    'padding:12px 0 16px!important;margin-bottom:18px!important}',
    '.journal-document[data-theme] .xy-littleh-page:not(.app-page) .block{',
    'margin-bottom:var(--gap-block)!important}',
    '.journal-document[data-theme] .xy-littleh-page:not(.app-page) p{',
    'margin-top:0!important;margin-bottom:var(--paragraph-gap,10px)!important}',
    '.journal-document[data-theme] .xy-littleh-page:not(.app-page) .prose{',
    'font-family:inherit!important;font-size:var(--fs-body)!important;',
    'line-height:var(--lh-body)!important}',
    '.journal-document[data-theme] .xy-littleh-page:not(.app-page) .side .txt{',
    'font-family:inherit!important;font-size:var(--fs-body)!important;',
    'line-height:var(--lh-body)!important}',
    '.journal-document[data-theme] .xy-littleh-page:not(.app-page) .sign,',
    '.journal-document[data-theme] .xy-littleh-page:not(.app-page) .foot{',
    'display:none!important}'
  ].join("\n");

  var STYLE_VARIANTS = [
    {
      id:"editorial",
      label:"Editorial",
      summary:"暖纸 · 克制",
      css:""
    },
    {
      id:"quiet",
      label:"Quiet",
      summary:"中性 · 紧凑",
      css:[
        '.journal-document[data-theme] {',
        '  --xy-paper: #fdfdfc;',
        '  --xy-paper-soft: #f4f4f2;',
        '  --xy-ink: #272627;',
        '  --xy-ink-soft: #666264;',
        '  --xy-accent: #725b64;',
        '  --xy-accent-soft: #f3eef0;',
        '  --xy-line: #dedbdc;',
        '  border-radius: 10px;',
        '}',
        '.journal-document[data-theme] h1 {',
        '  font-size: clamp(1.72rem, 6vw, 2.35rem);',
        '  letter-spacing: -.02em;',
        '}',
        '.journal-document[data-theme] h2 {',
        '  margin-top: 1.15em;',
        '}',
        '.journal-document[data-theme] blockquote {',
        '  border-radius: 8px;',
        '}'
      ].join("\n")
    },
    {
      id:"rose",
      label:"Rose",
      summary:"樱色 · 柔和",
      css:[
        '.journal-document[data-theme] {',
        '  --xy-paper: #fdf7f8;',
        '  --xy-paper-soft: #f7eaed;',
        '  --xy-ink: #38292e;',
        '  --xy-ink-soft: #79636a;',
        '  --xy-accent: #a64c66;',
        '  --xy-accent-soft: #f8e6eb;',
        '  --xy-line: #ead7dd;',
        '  border-radius: 16px;',
        '}',
        '.journal-document[data-theme] h1 {',
        '  color: #3a252c;',
        '}',
        '.journal-document[data-theme] blockquote {',
        '  background: #faedf0;',
        '}',
        '.journal-document[data-theme] [data-component-role="tip"] {',
        '  background: #f7e9ed;',
        '}'
      ].join("\n")
    },
    {
      id:"dusk",
      label:"Dusk",
      summary:"深灰 · 夜间",
      css:[
        '.journal-document[data-theme] {',
        '  --xy-paper: #2c282b;',
        '  --xy-paper-soft: #373135;',
        '  --xy-ink: #f2ebe8;',
        '  --xy-ink-soft: #b9adaa;',
        '  --xy-accent: #d59aab;',
        '  --xy-accent-soft: #3d2d33;',
        '  --xy-line: #4a4045;',
        '  --xy-code: #1d1a1c;',
        '  --xy-code-ink: #faf5f2;',
        '}',
        '.journal-document[data-theme] mark {',
        '  background: #5a4832;',
        '  color: #fff4de;',
        '}',
        '.journal-document[data-theme] table {',
        '  background: #2a2629;',
        '}',
        '.journal-document[data-theme] th {',
        '  background: #373135;',
        '}',
        '.journal-document[data-theme] tbody tr:nth-child(even) {',
        '  background: rgba(213, 154, 171, .055);',
        '}'
      ].join("\n")
    },
    {
      id:"ink",
      label:"Ink",
      summary:"黑白 · 杂志感",
      css:[
        '.journal-document[data-theme] {',
        '  --xy-paper: #f5f3ef;',
        '  --xy-paper-soft: #e9e6df;',
        '  --xy-ink: #1f1e1d;',
        '  --xy-ink-soft: #5f5b57;',
        '  --xy-accent: #722f34;',
        '  --xy-accent-soft: #eadcdd;',
        '  --xy-line: #cbc6bd;',
        '  border-radius: 3px;',
        '}',
        '.journal-document[data-theme] h1 {',
        '  font-size: clamp(2rem, 8vw, 3.15rem);',
        '  letter-spacing: -.035em;',
        '}',
        '.journal-document[data-theme] h2 {',
        '  padding-top: .75em;',
        '  border-top: 1px solid var(--xy-line);',
        '}',
        '.journal-document[data-theme] img,',
        '.journal-document[data-theme] video {',
        '  border-radius: 2px;',
        '}'
      ].join("\n")
    },
    {
      id:"mint",
      label:"Mint",
      summary:"清新 · 呼吸感",
      css:[
        '.journal-document[data-theme] {',
        '  --xy-paper: #f7fbf8;',
        '  --xy-paper-soft: #eaf3ee;',
        '  --xy-ink: #26332e;',
        '  --xy-ink-soft: #63736c;',
        '  --xy-accent: #3d7663;',
        '  --xy-accent-soft: #e2f0e9;',
        '  --xy-line: #d5e5dc;',
        '  border-radius: 14px;',
        '}',
        '.journal-document[data-theme] blockquote {',
        '  background: #eef6f1;',
        '}'
      ].join("\n")
    },
    {
      id:"newsprint",
      label:"Newsprint",
      summary:"报纸 · 紧凑",
      css:[
        '.journal-document[data-theme] {',
        '  --xy-paper: #f3efe5;',
        '  --xy-paper-soft: #e8e1d3;',
        '  --xy-ink: #24221e;',
        '  --xy-ink-soft: #635f56;',
        '  --xy-accent: #7d4031;',
        '  --xy-accent-soft: #eadbd5;',
        '  --xy-line: #c9c0b0;',
        '  border-radius: 0;',
        '}',
        '.journal-document[data-theme] h1 {',
        '  font-size: clamp(2rem, 8vw, 3rem);',
        '  letter-spacing: -.025em;',
        '}',
        '.journal-document[data-theme] h2 {',
        '  padding-top: .55em;',
        '  border-top: 1px solid var(--xy-line);',
        '}',
        '.journal-document[data-theme] p {',
        '  margin-bottom: .72em;',
        '}'
      ].join("\n")
    },
    {
      id:"paper",
      label:"Paper",
      summary:"纯白 · 极简",
      css:[
        '.journal-document[data-theme] {',
        '  --xy-paper: #ffffff;',
        '  --xy-paper-soft: #f5f5f3;',
        '  --xy-ink: #242322;',
        '  --xy-ink-soft: #696663;',
        '  --xy-accent: #8c4b5d;',
        '  --xy-accent-soft: #f7edf0;',
        '  --xy-line: #e6e3e1;',
        '  border-radius: 8px;',
        '  box-shadow: none;',
        '}',
        '.journal-document[data-theme] blockquote {',
        '  background: transparent;',
        '}'
      ].join("\n")
    }
  ];
  var littlehPages = window.XiaoyingLittleHPageTemplates;
  if (littlehPages && littlehPages.templates) {
    Object.keys(littlehPages.templates).forEach(function(key){
      var page = littlehPages.templates[key];
      if (!page || !page.pageStyleId || !page.fullPageCss) return;
      if (
        STYLE_VARIANTS.some(function(item){
          return item.id === page.pageStyleId;
        })
      ) return;
      STYLE_VARIANTS.push({
        id: page.pageStyleId,
        label: page.label || key,
        summary: "Little H · 完整页面效果",
        css: page.fullPageCss,
        pageTemplate: true
      });
    });
  }
  var appPages = window.XiaoyingAppPageTemplates;
  if (appPages && appPages.templates) {
    Object.keys(appPages.templates).forEach(function(key){
      var page = appPages.templates[key];
      if (!page || !page.pageStyleId || !page.fullPageCss) return;
      if (
        STYLE_VARIANTS.some(function(item){
          return item.id === page.pageStyleId;
        })
      ) return;
      STYLE_VARIANTS.push({
        id: page.pageStyleId,
        label: page.label || key,
        summary: "小樱随记 · 紧凑完整页面",
        css: page.fullPageCss,
        pageTemplate: true
      });
    });
  }
  if (
    window.XiaoyingFusedTemplate &&
    typeof window.XiaoyingFusedTemplate.pageCss === "function"
  ) {
    STYLE_VARIANTS.push({
      id: "fused-journal",
      label: "Long Story",
      summary: "紧凑长文 · 游记融合",
      css: window.XiaoyingFusedTemplate.pageCss(),
      pageTemplate: true
    });
  }
  if (
    window.XiaoyingSakuraFusionV2 &&
    typeof window.XiaoyingSakuraFusionV2.pageCss === "function"
  ) {
    STYLE_VARIANTS.push({
      id:"sakura-fusion-v2",
      label:"Sakura Fusion v2",
      summary:"31 区块 · 长日记与游记融合",
      css:window.XiaoyingSakuraFusionV2.pageCss(),
      pageTemplate:true
    });
  }

  function plainText(html){
    return String(html||"")
      .replace(/<style\b[\s\S]*?<\/style>/gi,"")
      .replace(/<[^>]*>/g,"")
      .replace(/&nbsp;|&#160;/gi," ")
      .trim();
  }
  function hasMedia(html){
    return /<(?:img|video|audio|table|figure)\b/i.test(String(html||""));
  }
  function escapeHtml(value){
    return String(value||"")
      .replace(/&/g,"&amp;")
      .replace(/</g,"&lt;")
      .replace(/>/g,"&gt;")
      .replace(/"/g,"&quot;")
      .replace(/'/g,"&#39;");
  }
  function metadataLine(options){
    var source=options||{};
    var parts=[
      source.date,
      source.weather,
      source.mood,
      source.place
    ].map(function(value){return String(value||"").trim()})
      .filter(Boolean);
    return parts.length
      ?parts.join(" · ")
      :"日期 · 天气 · 心情 · 地点";
  }
  function titleHtml(options){
    return "<h1>在这里写下标题</h1>";
  }
  function metaHtml(options){
    return '<p data-component-role="note-meta">'+
      escapeHtml(metadataLine(options))+
      "</p>";
  }
  function leadHtml(){
    return [
      '<p data-component-role="lead">',
      "用一两句话写下此刻最想留下的事。先写发生，再写为什么值得记住。",
      "</p>"
    ].join("");
  }
  function openingHtml(options){
    return [
      titleHtml(options),
      metaHtml(options),
      leadHtml()
    ].join("\n");
  }
  function completeTemplate(options){
    return [
      openingHtml(options),
      "<hr>",
      "<h2>此刻</h2>",
      "<p>从哪里开始？写下地点、天气、声音，或一个让你停顿的细节。</p>",
      '<blockquote data-component-role="quote-card">',
      "<p>把最想留下的一句话写在这里。</p>",
      '<p data-component-role="quote-source">—— 写下说话的人或来源</p>',
      "</blockquote>",
      "<h2>经过</h2>",
      "<p>按时间或因果展开。每一段只留一个重点，让文字自然往前走。</p>",
      '<p data-component-role="media-slot">在 Add → Photo 插入图片</p>',
      '<p data-component-role="caption">图注：画面里是谁、在哪里、为什么值得被看见。</p>',
      "<h3>几个片段</h3>",
      "<ul>",
      "<li>一个具体的细节</li>",
      "<li>一句记得的话</li>",
      "<li>一个还没有答案的问题</li>",
      "</ul>",
      '<table class="journal-simple-table" data-simple-table="true"><tbody>',
      "<tr><td><strong>时间</strong></td><td><strong>发生了什么</strong></td></tr>",
      "<tr><td>此刻</td><td>补充对应的经历、结果或感受</td></tr>",
      "</tbody></table>",
      '<blockquote data-component-role="tip">',
      "<p><strong>留给以后：</strong>写下一件想跟进的事，或一句想在下次回来时看到的话。</p>",
      "</blockquote>",
      '<p data-component-role="highlight">一句想让未来的自己记住的话。</p>',
      "<hr>",
      "<h2>余味</h2>",
      '<p data-component-role="closing">回到开头的问题，写下结论、变化或余味。结尾不必总结全部，只要让这段文字安静地落下。</p>',
      '<p data-component-role="signature">小樱随记 · '+escapeHtml(options&&options.date||"")+"</p>"
    ].filter(function(line){return line!==""}).join("\n");
  }
  function missingSections(html){
    var source=String(html||"");
    var sections=[];
    if(!/<blockquote\b/i.test(source)){
      sections.push([
        '<blockquote data-component-role="quote-card">',
        "<p>把最想留下的一句话写在这里。</p>",
        '<p data-component-role="quote-source">—— 写下说话的人或来源</p>',
        "</blockquote>"
      ].join(""));
    }
    if(!/<(?:ul|ol)\b/i.test(source)){
      sections.push("<ul><li>一个具体的细节</li><li>一句记得的话</li><li>一个还没有答案的问题</li></ul>");
    }
    if(!/<table\b/i.test(source)){
      sections.push(
        '<table class="journal-simple-table" data-simple-table="true"><tbody>'+
          "<tr><td><strong>时间</strong></td><td><strong>发生了什么</strong></td></tr>"+
          "<tr><td>此刻</td><td>补充对应的经历、结果或感受</td></tr>"+
        "</tbody></table>"
      );
    }
    if(!/data-component-role="tip"/i.test(source)){
      sections.push(
        '<blockquote data-component-role="tip">'+
          "<p><strong>留给以后：</strong>写下一件想跟进的事，或一句想在下次回来时看到的话。</p>"+
        "</blockquote>"
      );
    }
    if(!/data-component-role="closing"/i.test(source)){
      sections.push(
        "<hr>",
        '<p data-component-role="closing">回到开头的问题，写下结论、变化或余味。</p>'
      );
    }
    return sections.join("\n");
  }
  function mergeHtml(currentHtml,options){
    var source=String(currentHtml||"").trim();
    if(!plainText(source)&&!hasMedia(source)){
      return {
        mode:"empty",
        html:completeTemplate(options)
      };
    }
    var prefix=[];
    if(!/<h1\b/i.test(source))prefix.push(titleHtml(options));
    if(!/data-component-role="note-meta"/i.test(source)){
      prefix.push(metaHtml(options));
    }
    if(
      prefix.length===2&&
      !/data-component-role="lead"/i.test(source)
    ){
      prefix.push(leadHtml());
    }
    var supplement=missingSections(source);
    return {
      mode:"preserved",
      html:[
        prefix.join("\n"),
        source,
        supplement
      ].filter(Boolean).join("\n")
    };
  }
  function standaloneDocument(options){
    var source=options||{};
    var title=String(source.title||"小樱随记").trim()||"小樱随记";
    var content=String(source.html||completeTemplate(source)).trim();
    var extraCss=String(source.extraCss||"").trim();
    var pageTemplate=source.pageTemplate===true||
      /^(?:littleh-|fused-|app-)/.test(String(source.styleId||""))||
      /\bclass="[^"]*\bxy-littleh-page\b/i.test(content);
    var requestedBackground=String(source.background||"").trim();
    var pageBackground=/^(?:#[0-9a-f]{3,8}|rgba?\([^)]*\))$/i
      .test(requestedBackground)
      ?requestedBackground
      :"#f7f2ef";
    var requestedColor=String(source.color||"").trim();
    var pageColor=/^(?:#[0-9a-f]{3,8}|rgba?\([^)]*\))$/i
      .test(requestedColor)
      ?requestedColor
      :"#302a2c";
    var pageRoleCss=[
      '.journal-document [data-component-role="summary"]{',
      'margin:10px 0 12px;padding:10px 12px;',
      'border:1px solid rgba(190,155,165,.28);border-left:3px solid rgba(190,122,143,.62);',
      'border-radius:10px;background:rgba(255,250,247,.76);',
      'font-size:.94em;line-height:1.66;break-inside:avoid}',
      '.journal-document [data-component-role="contents"]{',
      'margin:10px 0 13px;padding:9px 12px 9px 29px;',
      'border:1px solid rgba(190,155,165,.22);border-radius:10px;',
      'background:rgba(255,250,247,.6);font-size:.9em;line-height:1.56;break-inside:avoid}',
      '.journal-document [data-component-role="contents"]>li+li{margin-top:2px}',
      '.journal-document [data-component-role="contents"]>li>p{margin:0}'
    ].join("\n");
    var styles=pageTemplate
      ?[
        pageCssForStyle(source.styleId),
        pageRoleCss,
        "*{box-sizing:border-box}",
        "html,body{margin:0;padding:0;min-height:100%;overflow-x:hidden}",
        "body{background:"+pageBackground+";color:"+pageColor+";padding:0;overflow-y:auto;-webkit-overflow-scrolling:touch}",
        "main{min-height:100vh;margin:0 auto;padding:0;max-width:none;border:0;border-radius:0}",
        ".journal-document img,.journal-document video{max-width:100%;height:auto}",
        ".journal-document figure{max-width:100%;min-width:0;margin-left:0;margin-right:0}",
        ".journal-document .journal-gallery{display:flex;gap:0;max-width:100%;",
        "overflow-x:auto;scroll-snap-type:x mandatory;scrollbar-width:none}",
        ".journal-document .journal-gallery::-webkit-scrollbar{display:none}",
        ".journal-document .journal-gallery>img,.journal-document .journal-gallery>video{",
        "display:block;flex:0 0 100%;width:100%;max-width:100%;height:auto;",
        "aspect-ratio:4/3;object-fit:cover;scroll-snap-align:start}",
        ".journal-document .journal-gallery>video{aspect-ratio:16/9}",
        ".journal-document .xy-littleh-page .ph{position:relative;cursor:pointer}",
        "@media print{html,body,main{background:#fff}}"
      ].join("\n")
      :cssForStyle(source.styleId)+"\n"+DOCUMENT_STYLE;
    if(extraCss)styles+="\n"+extraCss;
    return [
      "<!doctype html>",
      '<html lang="zh-CN">',
      "<head>",
      '<meta charset="utf-8">',
      '<meta name="viewport" content="width=device-width, initial-scale=1">',
      '<meta name="color-scheme" content="light">',
      "<title>"+escapeHtml(title)+"</title>",
      "<style>",
      styles,
      "</style>",
      "</head>",
      "<body>",
      '<main class="journal-document" data-theme="'+
        (pageTemplate?"page-template":"html-note")+'">'+
        content+
      "</main>",
      "</body>",
      "</html>"
    ].join("\n");
  }
  function cssForStyle(id){
    var variant=STYLE_VARIANTS.find(function(item){
      return item.id===String(id||"");
    })||STYLE_VARIANTS[0];
    return variant.css?NOTE_CSS+"\n"+variant.css:NOTE_CSS;
  }
  function pageCssForStyle(id){
    var variant=STYLE_VARIANTS.find(function(item){
      return item.id===String(id||"");
    });
    if(!variant||!variant.pageTemplate)return cssForStyle(id);
    var compact=/^littleh-/.test(String(id||""))
      ?"\n"+HERMES_COMPACT_STYLE
      :"";
    return variant.css+compact;
  }

  window.XiaoyingHtmlTemplate={
    css:NOTE_CSS,
    documentCss:DOCUMENT_STYLE,
    styleVariants:STYLE_VARIANTS,
    cssForStyle:cssForStyle,
    pageCssForStyle:pageCssForStyle,
    completeTemplate:completeTemplate,
    mergeHtml:mergeHtml,
    standaloneDocument:standaloneDocument,
    metadataLine:metadataLine
  };
})();
