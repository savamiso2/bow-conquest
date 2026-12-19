# BowConquest — 弓PvP 拠点占領戦

Paper **26.3**（Java 25）向けのプラグイン。仕様書「弓PvP ゲームシステム仕様 v0.1」のメインモード（2チームの拠点占領戦）と、タロット15キャラ、マップ自動生成を実装したもの。数値はすべて仮で、`config.yml` から変えられる。

## 入れ方
1. `BowConquest-0.1.0.jar` をサーバーの `plugins/` に入れて起動
2. `plugins/BowConquest/config.yml` で数値を調整（`/bp reload` で反映）
3. ソロで試すときは `/bp start force`

## 試合の流れ
1. 主催者が `/bp start`（観戦・進行役は先に `/bp spectate`）
2. 人数に合わせてマップを自動生成（8〜9人=小・拠点3 / 10〜16人=中・拠点3 / 17人以上=大・拠点5）
3. 自陣でキャラ選択（25秒、全員決まったら3秒で締め切り）→ カウントダウン → 開始
4. 拠点の円に立つと占領ゲージが進む（1人8秒、3人分まで速くなる、敵がいる間は止まる）
5. 持っている拠点1つにつき毎秒1点。目標点（400/500/700）か12分経過で終了
6. 自軍拠点の中では矢が2秒に1本補充、体力が毎秒1回復。自然回復はなし
7. 倒されると復活待ち（6/8/10秒、人数が少ない側は2秒短い）。チャットのボタンで「自陣／自軍拠点／前線の旗」から復活場所を選べる。待っている間はキャラ変更もできる
8. 敵陣に入ると毎秒ダメージ

## 操作
| キー | 動作 |
|---|---|
| 右クリック | 弓（全員共通・エンチャントなし） |
| 左クリック | スキル1 |
| Q | スキル2 |
| F | ウルト |

- 矢に乗るスキル（〇〇矢）は押すと「次の矢」に装填され、撃った瞬間にクールダウンが始まる。もう一度押すと解除
- スキルを使った直後は少しの間弓を引けない
- 殴りはダメージ0、ブロックの設置・破壊なし、落下ダメージあり
- ダメージ（仮）：フルチャージ頭14／胴7、半分以上4、半分未満2。体力20

## キャラ（スキル1 / スキル2 / ウルト）
| | キャラ | 役割 | 左クリック | Q | F |
|---|---|---|---|---|---|
| VII | 戦車 | 突撃 | ステップ | 煙矢 | 一斉突撃 |
| XV | 悪魔 | 突撃 | グラップル矢 | 引き寄せ矢 | 爆裂矢 |
| XVI | 塔 | 突撃 | 疾走 | 閃光矢 | 雷の矢 |
| IX | 隠者 | 狙撃 | 静音矢 | 足場矢 | 狙撃の構え |
| I | 魔術師 | 狙撃 | 貫通矢 | 囮人形 | 光の三矢 |
| XVII | 星 | 狙撃 | 滑空 | 跳躍パッド | 矢の雨 |
| II | 女教皇 | 偵察 | 索敵矢 | 罠糸 | 鷹の目 |
| XVIII | 月 | 偵察 | 足跡追い | 蔓のカーテン | 千里眼 |
| 0 | 愚者 | 偵察 | 聴音 | 鷹放ち | 追い風 |
| IV | 皇帝 | 防衛 | 盾壁 | 守りの輪 | 鉄壁の陣 |
| XII | 吊るされた男 | 防衛 | 足止め網 | 氷の壁 | 氷結領域 |
| XI | 正義 | 防衛 | 見張り石 | 占領ジャマー | 拠点封鎖 |
| XIV | 節制 | 支援 | 応急手当 | 補給箱 | 全軍補給 |
| XIX | 太陽 | 支援 | 占領の号令 | 前線の旗 | 進軍旗 |
| X | 運命の輪 | 支援 | ノックバック矢 | 重力球 | 大渦 |

同じキャラは1チーム1人まで。ウルトは矢で与えたダメージと占領で溜まる（60で満タン、倒されても消えない）。

## マップ自動生成
- 点対称（赤は西、青は東）。拠点は西から A・B・C（5つのときは A〜E）。真ん中は高台
- 高さは地上・中段（3）・高台（5〜6）の3段以上。高台へは坂が複数＋中段の張り出し経由
- 拠点どうしを結ぶ直線は背の高い物を置かない「射線レーン」。それ以外に壁・柱・箱・窓付きの小屋・はしごで登る狙撃塔・中段の台
- 生成後に「自陣から全拠点と敵陣まで歩いて行けるか」を自動で確認し、ダメならシードを変えて作り直す
- 専用のワールド `bowpvp_arena`（空っぽの世界）に作る。`/bp map [シード] [small|medium|large] [3|5]` で試し生成、`/bp tp` で見に行ける
- 使うブロックは `config.yml` の `map.palette` で全部差し替えられる（リソースパックで見た目を変える前提の仮ブロック）

## コマンド（/bp = /bowconquest）
| コマンド | 内容 |
|---|---|
| `/bp pick [キャラ]` | キャラ選択（引数なしで選択画面） |
| `/bp chars` / `/bp status` | キャラ一覧 / 試合の状態 |
| `/bp start [force] [シード]` | 試合開始（force で人数不足でも開始） |
| `/bp stop` | 試合を止める |
| `/bp team <プレイヤー> <red\|blue\|auto>` / `/bp shuffle` | チーム指定 / 指定を消す |
| `/bp spectate [プレイヤー]` | 観戦・進行役の切り替え |
| `/bp map ...` / `/bp tp` | マップの試し生成 / 見に行く |
| `/bp setlobby` | 試合後に戻る場所 |
| `/bp reload` / `/bp ult` | 設定の読み直し / 自分のウルトを満タン（テスト用） |

`bowconquest.admin`（OP）以外は pick / chars / status / help だけ使える。

## カスタムテクスチャ・シェーダー用のフック
`config.yml` の `models.enabled: true` にすると、配るアイテムと置き物に `item_model` が付く（名前空間は `models.namespace`、初期値 `bowconquest`）。

- 弓: `bowconquest:bow`
- スキルアイコン: `bowconquest:skill/<スキルID>`
- キャラカード: `bowconquest:card/<キャラID>`（`chariot`, `devil`, `tower`, `hermit`, `magician`, `star`, `high_priestess`, `moon`, `fool`, `emperor`, `hanged_man`, `justice`, `temperance`, `sun`, `wheel_of_fortune`）
- 置き物: `bowconquest:gadget/<種類>`（`jump_pad`, `watchstone`, `tripwire`, `capture_jammer`, `snare`, `supply_box`, `forward_flag`, `war_banner`）
- ホットバーの空き: `bowconquest:ui/empty`

スキルID: `step smoke_arrow grapple_arrow pull_arrow sprint flash_arrow silent_arrow scaffold_arrow pierce_arrow decoy glide jump_pad seeker_arrow tripwire track vine_curtain listen hawk_release shield_wall guard_ring snare ice_wall watchstone capture_jammer first_aid supply_box rally forward_flag knockback_arrow gravity_orb`、ウルトID: `all_out_charge blast_arrow thunder_arrow sniper_stance triple_light arrow_rain hawk_eye clairvoyance tailwind iron_fortress frost_field lockdown full_resupply war_banner maelstrom`

演出（パーティクルと音）は `util/Fx.java` に集めてあるので、シェーダーやパーティクルを差し替えるときはそこを触る。HUD は `game/HudManager.java`（文字だけで組んであるので、フォントHUDに置き換えやすい）。

## ビルド
```
./gradlew build   # または gradle build（JDK 25 が必要）
```
出力: `build/libs/BowConquest-0.1.0.jar`

## まだのこと・注意
- 実サーバーでの動作確認はまだ（コンパイルとマップ生成の自動テストまで）。最初は `/bp start force` と `/bp ult` で1人で一通り触ってみてほしい
- 「光らせる」系（索敵矢・千里眼など）はバニラの発光を使っているので、光った本人の味方からも見える
- サブモード（1v1・FFA）は未実装
