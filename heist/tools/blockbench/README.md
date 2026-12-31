# Blockbench ボクセルモデル製作ツール

弓の企画のお宝モデル22種(最初の5種+大物15種+黄金像2種)を作ったスクリプト一式。部品をコードで書くと、テクスチャを自動で描き、Blockbench に開き、4つのファイルに保存する。

## 中身

| ファイル | 役割 |
|---|---|
| `scripts/lib.js` | 部品の組み立て、テクスチャの自動描き込み、ちらつき検査 |
| `scripts/kit.js` | 表示設定の計算、木目・傷・ドット絵の補助、まとめて組み立てる `run()` |
| `scripts/loader.js` | Blockbench の中で動く。読み込み・確認画像・保存 |
| `scripts/validate.py` | 保存したファイルの検査と zip 化 |
| `scripts/skin.js` | PNG を読む。スキンの色を一覧にする |
| `examples/template.js` | ひな形 |
| `examples/first-treasures.js` `large-treasures.js` `player-statue.js` | 実際に使った定義 |

各ファイルの先頭に、使い方と引数を書いてある。

## 必要なもの

- Node.js と Python 3(追加ライブラリは不要)
- **Blockbench のデスクトップ版を起動しておく**。MCP プラグインを入れ、Claude Code に `blockbench` として登録しておく
- 確認した環境: Windows 11、Blockbench 5.2.4。MCP プラグインは 1.10.1 で全モデルを作った

`ECONNREFUSED` と出たら、Blockbench が起動していないか、プラグインが止まっている。

## 使う順番

### 1. 定義を書いて組み立てる

作業フォルダを決め、環境変数 `BBTOOLS_OUT` に入れる(なければ `実行した場所/bb-work`)。

```bash
BBTOOLS_OUT="C:/work/bb" node examples/template.js
```

PowerShell なら `$env:BBTOOLS_OUT='C:/work/bb'; node examples/template.js`。

| 表示 | 意味と直し方 |
|---|---|
| `TOO BIG` | `m.max` を超えた。回転した角のはみ出しも数えるので、少し内側へ |
| `RANGE` | 座標が -16〜32 の外 |
| `zfight A~B` | 自動で縮めても残ったちらつき。どちらかを 0.1 以上ずらす |
| `atlas ... OVERFLOW` | テクスチャが128に入らない。面を減らすか、模様を単純にする |
| `thin:` | 0.9px より薄い部品。わざとでなければ厚くする |

### 2. Blockbench に読み込む

`risky_eval` で次を実行する(2か所のパスを直す)。Blockbench を再起動するたびに必要。

```js
(async()=>{const src=await new Promise((r,x)=>{Blockbench.read(['ツールのフォルダ/scripts/loader.js'],{readtype:'text',errorbox:false},f=>r(f[0].content));setTimeout(()=>x(new Error('read timeout')),8000);});const a=await(0,eval)(src);__bow.init('C:/work/bb');return a;})()
```

`"ready"` が返れば成功。

### 3. 見て直す

```js
(async()=>{try{return await __bow.grid(['candlestick'],'check');}catch(e){return String(e.stack)}})()
```

作業フォルダの `check.png` に、斜め前・正面・斜め後ろが並ぶ。画像を開いて見て、定義を直し、1からくり返す。

### 4. 保存して検査する

```js
(async()=>{try{return await __bow.save('candlestick','C:/work/out','名前空間','item');}catch(e){return String(e.stack)}})()
```

出力先のフォルダは先に作っておく。**同じ名前のファイルは上書きされる。**

```bash
python scripts/validate.py C:/work/out candlestick --max 8,14,8 --zip C:/work/out.zip
```

## Blockbench MCP の注意

- `risky_eval` に渡すコードには、コメント(`//` と `/* */`)と `console.` を書けない。文字列や正規表現の中の `//` も弾かれるので、`http://` や `/\//g` も避ける。`loader.js` はファイルから読むので、コメントがあってもよい
- 書き出した JSON では、初期値と同じ表示設定(`fixed` など)が消える。`__bow.save` は補うが、手で書き出すと抜ける
- 保存の前に編集モードへ戻す(`__bow.save` は自動で戻す)
- モデルの中心 (8, y, 8) は、画面の3D空間では (0, y, 0) に来る。自分でカメラを置くときは x と z から8を引く
- `__bow.load` は、前にこのツールで開いた同じ名前のタブを閉じて作り直す。Blockbench で手直ししたら、先に保存する

## 形のコツ

- 1部品につき回転は1軸、角度は ±22.5 と ±45 だけ。斜めにしたい所は、回した箱を重ねて作る
- 丸い物は `disc`、輪や弓なりの物は `ring`。直径を変えて重ねると胴のふくらみになる
- 大きな塊 → 中くらいの部品 → 小さな飾りの順に置く。4×4より広い無地の面は、段差か模様で割る
- 頭や顔は幅・高さ・奥行きをそろえる。1割違うだけで「顔が細長い」と言われる
- 台座・手・持ち物で、遠くからでも何か分かる輪郭を作る。目や宝石など目立つ色は全体の1割まで

## テクスチャのコツ

- 暗く沈むときは、部品を変えずに `m.lift={素材:.4}` で明るくする
- ザラザラして見えたら `m.noise` を下げる(0.3〜0.45くらい)
- 丸い胴が輪を積んだように見えたら、`paint` で横面の `c.lv` を直接決め、縁の陰影を消す
- 錆や緑青は `c.r2>.965` のように位置で決まる乱数で少しだけ入れる。毎回同じ結果になる
- 顔や文字は `pix()` で面にドット絵を置く

## 失敗したこと

| 起きたこと | 原因と対処 |
|---|---|
| 絵画が手に持つと寝てしまった | 薄い物は三人称の回転を `[75,180,0]` にする |
| 鈴や樽の栓で大きさの上限を超えた | 飛び出した飾りも数える。内側へ寄せた |
| `.json` と `.bbmodel` の要素数が合わない | 完全に隠れた部品が原因。今は自動で捨てる |
| 立像の顔が縦に2割伸びた | 高さだけ増やして上限に合わせたため。頭は立方体のまま、体を詰める |
| スキンの頭を金一色に置き換えたら、横と後ろがのっぺりした | 正面と横・後ろで明るさの差を変えて強調した |

## まだ確かめていないこと

- マイクラの中での見え方は、このツールでは確かめられない。Blockbench の表示モードで見るだけ
- Mac と Linux では試していない
