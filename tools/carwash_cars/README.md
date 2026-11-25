# Спрайты машинок «Автомойки игрушек»

Исходники: «5 Free Toy Cars» (Popyca Studio, CC0), GLB. В репозиторий не кладутся.

1. Положить `*.glb`, `three.min.js` (r128) и `page.html` в один каталог, поднять `python3 -m http.server 8765`.
2. `node render.js` — рендерит в боковом виде кузов без колёс и по одному колесу (переднее/заднее) + `meta.json`.
3. `python3 build.py <каталог_с_рендерами> app/src/main/res/drawable-nodpi` — делает обводку, пишет `cw3_<id>_{body,glass,wf,wr}.webp` (стёкла отдельным слоем, в кузове на их месте дырки) и печатает таблицу для `CW_CARS` в `CarWashRoomScreen.kt`.

4. Водитель — Пузик: головы `cw3_puzik_{sad,calm,happy,sing}.webp` печёт `tools/alien_model/bake_sheets.py`; в игре он рисуется под стеклом (`cwToy`), якорь `faceX/faceY/faceK` берётся из самого широкого стекла.
