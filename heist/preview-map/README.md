# 手作りマップの試作「沈んだ宝物都」

ブラウザで見られる試作。プラグイン本体にはまだ組み込んでいない。

- `map.js` マップ本体。赤側を座標で組み、点対称に写す。各ブロックの `mc` は Minecraft で置きかえる候補。Node からも読める
- `art.js` 16×16 のテクスチャ（コードで描く）
- `engine.js` メッシュ化、光、描画 / `sound.js` 音（録音は `snd/`、出典は `snd/CREDITS.md`） / `main.js` 操作と HUD
- `loot.json` 戦利品20種のモデル（`heist/models` から作った）

開くときは、このフォルダを簡単な HTTP サーバーで配信する（例: `python3 -m http.server`）。
