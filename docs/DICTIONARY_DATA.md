# Local dictionary data

The phone dictionary is built into
`src/main/assets/journal-dictionary.sqlite.gz` and does not use Wiktionary at
runtime.

- Meanings: [chinese-xinhua](https://github.com/pwxcoo/chinese-xinhua), MIT
  licensed; the upstream project notes that its source data was collected from
  public web material.
- Pronunciations: [CC-CEDICT](https://www.mdbg.net/chinese/dictionary?page=cc-cedict),
  CC BY-SA 4.0.

Rebuild the asset after changing source data:

```powershell
python scripts/build_local_dictionary.py `
  word.json ci.json idiom.json cedict_1_0_ts_utf-8_mdbg.txt.gz `
  src/main/assets/journal-dictionary.sqlite.gz
```

Wikipedia and Baidu Baike summaries are fetched inside the app on an explicit
tap. Successful summaries are cached for offline reading in
`journal-reference-cache.json`; the app never opens an external browser for
these lookups.
