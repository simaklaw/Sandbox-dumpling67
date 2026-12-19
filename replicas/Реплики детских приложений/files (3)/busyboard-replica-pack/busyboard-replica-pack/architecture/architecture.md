# Архитектура клона

## Стек (рекомендация)
| Слой | Выбор | Почему |
|---|---|---|
| Язык | TypeScript | агентам проще держать контракты между сценами |
| Движок | **Phaser 3** | сцены, tween'ы, частицы, ввод, Matter-физика «из коробки» |
| Физика | Matter.js (в составе Phaser) | кубики, шарики, бильярд, блоки |
| Сборка | Vite | быстрый dev-цикл |
| Упаковка | Capacitor → Android APK/AAB | офлайн, доступ к Play |
| Звук | Web Audio через Phaser Sound + свой пул | низкая задержка |
| Локализация | i18next, JSON на язык | голос цифр/букв по локали |
| Хранилище | не нужно (кроме настройки «звук вкл/выкл») | игры без сохранений |

Альтернатива без движка: PixiJS + matter-js. Flutter/Flame тоже подойдёт, но физика и рисование на canvas проще в Phaser.

## Структура проекта
```
src/
  main.ts                 запуск Phaser, конфиг 360x780, scale FIT, портрет
  config/
    tokens.ts             из design/tokens.json
    physics.ts            константы из mechanics/physics.md
    games.ts              реестр игр (см. ниже)
  core/
    SceneBase.ts          базовая сцена: HomeButton, фон, resize
    Audio.ts              пул голосов, preload по игре, mute
    Input.ts              мультитач, жесты drag/swipe/shake
    Locale.ts
    ParentGate.ts
  ui/
    HomeButton.ts  Sticker.ts  ObjectButton.ts  Toggle.ts  Slider.ts
    PaletteSwatch.ts  Arrows.ts  Counter.ts
  scenes/
    Boot.ts  Splash.ts  Hub.ts
    games/
      g02_lamp/  g03_tractor/  ...  g46_magic_sounds/
        index.ts  assets.ts  (assets.ts — список файлов для preload)
  assets/
    svg/  audio/  fonts/  atlases/
public/
docs/                     эти файлы пакета
```

## Контракт мини-игры
Каждая игра — одна сцена Phaser, регистрируется в `config/games.ts`:

```ts
export interface GameDef {
  id: string;            // 'g02_lamp'
  scene: string;         // ключ сцены
  stickerKey: string;    // текстура стикера в хабе
  assets: AssetManifest; // что грузить при входе (и выгружать при выходе)
  order: number;         // порядок в хабе
}

export abstract class MiniGame extends SceneBase {
  abstract create(): void;      // построить объекты
  update(dt: number) {}         // опционально
  shutdown() {}                 // освободить аудио/физику/слушатели
}
```

Правила для агента:
1. Игра не знает про хаб: возврат только через `HomeButton` (в `SceneBase`)
2. Все числа (скорости, размеры, цвета) берутся из `config/*`, без магических чисел в коде игры
3. На входе игра загружает **только свои** ассеты, на выходе освобождает
4. Любой видимый объект получает хотя бы один `pointerdown` с реакцией (принцип «всё интерактивно»)
5. Нет текста в UI, кроме цифр и букв клавиатуры

## Хаб
- Вертикальный скролл (инерция), 2 колонки шахматно, карточки из `GAMES` по `order`
- Рисует только видимые карточки + 1 экран запаса (виртуализация)
- Внизу `ADS` и `MORE GAMES`: оба за `ParentGate`. Если рекламы не будет, уберите кнопки
- Бэк-кнопка Android: из игры → хаб, из хаба → системный диалог выхода (или сразу выход)

## Скейлинг
- `Phaser.Scale.FIT` по ширине 360, высота динамическая в диапазоне 640–860; фон каждой игры должен тянуться по вертикали (повторяющиеся/растягиваемые зоны), UI закреплять к низу
- Safe area: `env(safe-area-inset-*)`

## Производительность
- Цель 60 FPS на телефоне 2019 года, ≤ 150 МБ ОЗУ
- Атласы ≤ 2048×2048, одна игра ≤ 8 МБ текстур
- Сжатие звука OGG 64 kbps; общий размер APK ≤ 120 МБ

## Детская аудитория и магазины
- Google Play Families Policy: рекламные SDK только из списка «Families self-certified», без персонализации, без сбора идентификаторов; рекламу не показывать во время игры
- Согласие родителей, privacy policy обязательны
- Без внешних ссылок без родительского гейта
- Без покупок внутри приложения (как в оригинале «absolutely free»), монетизация — только реклама или платная версия
