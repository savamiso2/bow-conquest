---
name: blockbench-voxel-modeler
description: マイクラのボクセルモデル(アイテム・設置物・お宝・像・家具・武器など)を、Blockbench MCP と付属スクリプトで回転部品とテクスチャ込みで作り、.bbmodel/.json/.png/プレビューまで保存する。「Blockbenchで作って」「モデル作って」「ボクセル直して」「スキンから像を作って」「大物を増やして」のように、リソースパック用の3Dモデルを作る・直す・量産するときは、Blockbenchと言われなくても使う。2Dアイコンのドット絵やプラグインのコードには使わない。
---

# Blockbench ボクセルモデル製作

部品(直方体)を JavaScript で書き、スクリプトが陰影付きのテクスチャを描き、Blockbench に読み込んで目で確認し、保存する。
形の良し悪しの基準(要素数、面の分割、陰影)は `mc-voxel-model-quality` があれば先に読む。このスキルは作る手段のほう。

手順とコマンドは `README.md` にある。作り始める前に読む。要点:

1. 大きさの上限・正面・置き方・持ち方を決める。上限には飛び出した部分も含む(当たり判定に使われることが多い)
2. `examples/template.js` を写して定義を書く。形が近いものが `examples/large-treasures.js` にあれば参考にする
3. `node` で組み立てる。`TOO BIG` `RANGE` `zfight` `OVERFLOW` `thin` の表示を見て直す
4. Blockbench に `scripts/loader.js` を読み込み、`__bow.grid` で3方向の画像を作り、**自分の目で見て**直す。数字の検査だけでは顔の伸びや分かりにくい形に気づけない
5. `__bow.save` で保存し、`scripts/validate.py` で検査する
6. プレビュー画像を見せ、マイクラの中で未確認なら、そう伝える

保存は同名を上書きする。既にあるモデルを直すときは、先に元の4ファイルを別の場所へ写しておく。
