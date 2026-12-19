# Тир (индекс 4): причина «стреляет только вниз»

Статус: причина установлена, правка **не внесена** (файл экрана 66 КБ,
инструмент правки обрезает его на 34 КБ — перезапись потеряла бы половину комнаты).

## Что проверено и оказалось корректным

Направление выстрела в `ScarecrowArcheryScreen.kt` считается правильно:

```kotlin
private fun aimPull(off: Offset): Offset =
    if (off.y < 0f) Offset(-off.x, -off.y) else off

private fun upwardPull(dir: Offset): Offset {
    val minY = sin(12f * PI.toFloat() / 180f)
    if (dir.y >= minY) return dir
    ...
}

val aimed = aimPull(bowDragOffsetPx)
val pullDirection = if (pullDistance > 0f) upwardPull(aimed / pullDistance) else Offset(0f, 1f)
var v = -pullDirection * launchSpeed(power, GRAVITY_DP * dens, bowCenterPx.y)
```

При натяжении вниз `pullDirection.y > 0`, значит `v.y < 0`, а отрицательный Y
в экранных координатах — это вверх. Менять здесь знаки не нужно.
Все прошлые попытки «починить знак» лечили не то место.

## Причина 1. Стрела стартует внутри мишени

Декоративный шест объявлен полноценной зоной попадания:

```kotlin
// туловище и шест
if (abs(lx) <= 50f * u && ly in (-4f * u)..(118f * u)) return HitZone.BODY
if (abs(lx) <= 14f * u && ly in (118f * u)..(200f * u)) return HitZone.BODY   // шест
```

Масштаб чучела зависит только от ширины:

```kotlin
scarecrowScale = (width / (320f * density)).coerceIn(0.85f, 1.25f)
```

А лук привязан к высоте: `bCenter = Offset(width / 2f, height * 0.68f)`.

Расчёт зазора между низом шеста и стартом стрелы:

| Экран, dp | Низ шеста | Старт стрелы | Зазор |
|---|---:|---:|---:|
| 393 × 873 | 456 | 574 | +118 |
| 360 × 800 | 441 | 537 | +96 |
| 360 × 640 | 405 | 428 | +23 |
| 320 × 480 | 288 | 316 | +28 |

На коротких экранах шест опускается к луку, и стартовая точка попадает
внутрь зоны `BODY`. Стрела «попадает» в первом же подшаге — визуально
она не летит, а падает у лука. Это и воспринимается как «стреляет вниз».

## Причина 2. Пунктир прицела не совпадает с выстрелом

Прицел считается без помощи:

```kotlin
initialVelocity = -pullDirection * launchSpeed(power, GRAVITY_DP * density, bCenter.y)
```

А выстрел — с помощью:

```kotlin
v = assistLaunch(start, v, GRAVITY_DP * dens, scarecrowCenterPx + Offset(...), scarecrowVxPx, 110f * dens)
```

`assistLaunch` поворачивает вектор до ±10° и смешивает на 0.65.
Пунктир обещает одно, стрела летит другим.

## Патч 1. Убрать шест из зоны попадания

В `hitZoneAt` удалить строку:

```kotlin
if (abs(lx) <= 14f * u && ly in (118f * u)..(200f * u)) return HitZone.BODY   // шест
```

Шест остаётся нарисованным, но мишенью больше не является.

## Патч 2. Масштаб мишени с учётом высоты

Заменить:

```kotlin
scarecrowScale = (width / (320f * density)).coerceIn(0.85f, 1.25f)
```

на:

```kotlin
scarecrowScale = minOf(
    width / (320f * density),
    height / (900f * density)
).coerceIn(0.72f, 1.25f)
```

Нижняя граница снижена с 0.85 до 0.72, чтобы на коротком экране чучело
не наползало на лук.

## Патч 3. Свести прицел и выстрел к одной функции

В блоке расчёта пунктира применять ту же помощь, что и настоящий выстрел:

```kotlin
var aimV = -pullDirection * launchSpeed(power, GRAVITY_DP * density, bCenter.y)
if (scarecrowCenterPx != Offset.Zero) {
    aimV = assistLaunch(start, aimV, GRAVITY_DP * density,
        scarecrowCenterPx + Offset(...), scarecrowVxPx, 110f * density)
}
initialVelocity = aimV
```

Тогда пунктир и стрела используют одну модель.

## Проверка после правок

- Натяжение вниз → стрела уходит вверх.
- Натяжение вниз-влево → летит вверх-вправо.
- Натяжение вниз-вправо → летит вверх-влево.
- Взмах вверх → летит вверх.
- На экране 320×480 стрела не «застревает» у лука.
- Пунктир совпадает с фактической траекторией.
- Попадание в голову и тело засчитывается, в шест — нет.
