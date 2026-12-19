# Architecture (предложение, не решение)

Автор решения: ты. Ниже вариант, который лучше всего ложится на вайбкодинг и твой прошлый опыт (PWA → Capacitor).

## Стек

| слой | выбор | почему |
| --- | --- | --- |
| Язык | TypeScript | типы дают ИИ-агенту рельсы |
| 3D | Three.js (WebGL2) | раннер из 3 полос, мало геометрии, легко на мобильных |
| Сборка | Vite | быстрый dev, PWA-плагин |
| UI меню | HTML/CSS поверх canvas (без React для HUD) или Preact | меню проще в DOM, чем в WebGL |
| Состояние | один store (zustand-подобный) + сохранение в IndexedDB | офлайн |
| Аудио | Web Audio API | SFX + музыка |
| Упаковка | PWA сначала, затем Capacitor (Android) | как в проекте цикла |
| Бэкенд | нет в v1 | нет друзей и лидербордов |
| Реклама / платежи | интерфейсы-заглушки (AdProvider, PurchaseProvider) | подключать позже и по решению |

Альтернатива: Godot 4 (экспорт в Android нативно). Если важна производительность на дешёвых телефонах, Godot надёжнее; если важна скорость вайбкодинга в браузере, Three.js.

## Модули

```
src/
  core/        loop (fixed step 60Hz), input (swipes), rng (seeded), time
  world/       track generator, segment patterns (json), obstacle pool, coin pool, camera rig
  player/      runner controller (lane, jump, roll), collision (AABB), state machine
  chase/       guard+dog follower
  powerups/    magnet, sneakers, jetpack, double-mult, board, score-booster, headstart
  score/       score, multiplier, run summary
  meta/        missions, economy (coins, keys), shop catalog, daily rewards, events, hype/collection (City-версия)
  ui/          screens (lobby, run-hud, pause, results, shop, upgrades, missions, settings), modal system, i18n
  platform/    storage, ads (stub), purchases (stub), haptics, analytics (off by default)
  assets/      ТОЛЬКО свои ассеты
```

## Данные (схема для IndexedDB / будущего Postgres)

```
player(id, nickname, coins, keys, boards, stars, hype, high_score, settings_json, last_seen_at)
run(id, player_id, score, coins, mode, started_at, ended_at)
mission(id, set_no, type, target, progress, reward_json, status)
powerup(player_id, type, owned, level)
character(player_id, character_id, owned, level, tokens)
reward_claim(player_id, slot, claimed_at)
event(id, kind, ends_at, progress, steps)
```

## Порядок сборки

1. Каркас + игровой цикл + камера + пустая трасса с 3 полосами.
2. Управление, прыжок, пригибание, хитбоксы.
3. Генератор сегментов, препятствия, монеты.
4. Счёт, множитель, HUD, пауза, конец забега, итоги.
5. Погоня (охранник + собака) и столкновения.
6. Бонусы (магнит, кроссовки, ранец, двойной множитель, доска).
7. Лобби, шапка валют, сохранение.
8. Миссии, множитель по наборам, апгрейды, магазин (с виртуальной валютой, без реальных платежей).
9. Дневные награды, коробки, «С возвращением».
10. Настройки, i18n (RU/EN), юр. экраны.
11. Только после этого: коллекция и Hype (City-слой), события.
12. Тесты, паритет, ребрендинг, запуск.

## Риски

- Производительность на слабых Android в WebGL: бюджет 100 draw calls, текстурные атласы, без теней в реальном времени.
- Права на всё, что в проекте похоже на оригинал: имя, персонажи, музыка, графика (см. brand.md).
- Антифрод экономики нужен только при появлении сервера.
