package com.example.data

import com.example.data.local.StickerEntity

/**
 * Канонический каталог наклеек детского альбома.
 *
 * Поле emoji сохранено только ради старой Room-схемы и существующих сейвов:
 * UI выбирает рисованную иконку по стабильному id. Для новых игр дистанция не
 * используется; яркий маркер события хранится в biome="Игровая награда", а
 * requiredDistance=0 выносит их в начало сортировки DAO без миграций схемы.
 * Дистанционные наклейки runner-а проверяются отдельно и только при
 * requiredDistance > 0, иначе событие-наклейки открывались бы при любом забеге.
 */
object StickerCatalog {
    const val EVENT_BIOME = "Игровая награда"
    const val RAINBOW_ID = "stk_rainbow_garden"
    const val SURPRISE_COLLECTION_ID = "stk_surprise_collection"
    const val SHAPE_MASTER_ID = "stk_shape_master"

    val ALL: List<StickerEntity> = listOf(
        StickerEntity(
            RAINBOW_ID,
            "Радужная лужайка",
            "Вырасти пять цветов и вызови первую радугу",
            "*",
            EVENT_BIOME,
            0
        ),
        StickerEntity(
            SURPRISE_COLLECTION_ID,
            "Все сюрпризы",
            "Открой всех героев из коробочек",
            "*",
            EVENT_BIOME,
            0
        ),
        StickerEntity(
            SHAPE_MASTER_ID,
            "Мастер фигурок",
            "Собери набор на уровне только по форме",
            "*",
            EVENT_BIOME,
            0
        ),
        StickerEntity("stk_first_step", "Первый шажок", "Пробеги первые 50 метров", "🥟", "Кухня 67", 50),
        StickerEntity("stk_crispy_toast", "Хрустящий тостик", "Покори дистанцию 100 метров", "🍞", "Кухня 67", 100),
        StickerEntity("stk_ice_crystal", "Ледяная снежинка", "Доберись до Морозного Холодильника (160м)", "❄️", "Морозный Холодильник", 160),
        StickerEntity("stk_polar_bear", "Мишка-Пингвин", "Преодолей ледяную дорожку (220м)", "🐧", "Морозный Холодильник", 220),
        StickerEntity("stk_glacier_slide", "Скользун по льду", "Удержи равновесие на льду (280м)", "⛸️", "Морозный Холодильник", 280),
        StickerEntity("stk_ice_cream", "Пломбирчик", "Добеги до конца ледяного мира (340м)", "🍦", "Морозный Холодильник", 340),
        StickerEntity("stk_cloud_walker", "Облачный странник", "Взлети в Чайные Облака (400м)", "☁️", "Чайная Гора", 400),
        StickerEntity("stk_steamy_kettle", "Чайник-Паровичок", "Взлети на струе теплого пара (460м)", "🫖", "Чайная Гора", 460),
        StickerEntity("stk_rainbow_jelly", "Мармеладное желе", "Соверши супер-прыжок на желе (520м)", "🍮", "Чайная Гора", 520),
        StickerEntity("stk_golden_six", "Золотой Пельмень 67", "Легендарный забег на 600 метров!", "🏆", "Чайная Гора", 600),
        StickerEntity("stk_shield_master", "Мастер Пузыря", "Пройди сквозь все преграды (700м)", "🛡️", "Чайная Гора", 700),
        StickerEntity("stk_cosmic_pelmen", "Космический Пельмешек", "Великий чемпион кухни и вселенной (800м)!", "🚀", "Чайная Гора", 800)
    )

    fun isEvent(sticker: StickerEntity): Boolean = sticker.biome == EVENT_BIOME
}
