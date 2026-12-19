# Recon map: Subway Surfers (classic) + Subway Surfers City (Android)

Scope: оба раннера целиком, что видно на 33 скриншотах и в двух карточках Google Play. Ядро для клона: бесконечный 3-полосный раннер + мета-слой (миссии, множитель, коллекция, магазин, события).
For: собственный продукт Simak (после ребрендинга).
Date: 2026-12-13
Confidence legend: [S] видно на скриншоте, [P] со страницы Google Play, [G] общее знание жанра, не подтверждено материалами, [?] догадка.

## Sources

| # | source | URL | notes |
| --- | --- | --- | --- |
| 1 | Google Play: Subway Surfers (classic) | https://play.google.com/store/apps/details?id=com.kiloo.subwaysurf | 1B+ загрузок, 4.6, 41.5M оценок, Everyone 10+, обновлено 16.10.2026, версия в настройках 3.69.0-95456 |
| 2 | Google Play: Subway Surfers City | https://play.google.com/store/apps/details?id=com.sybogames.subway.surfers.game | 10M+, 4.5, 342K оценок, 16+, обновлено 08.12.2026, офлайн-режим |
| 3 | Скриншоты пользователя, Subway.zip | локально | 22 шт. classic (RU-интерфейс, регион Россия, цены в ₽), 11 шт. City (EN) |

Не использовались: help center, changelog, видео. Для следующего раунда рекона стоит взять help-центр SYBO и записи прохождения: с ними можно измерить скорости и тайминги.

## Core loop

Свайпами меняешь полосу, прыгаешь и пригибаешься, пока бежишь по рельсам от охранника с собакой; собираешь монеты и бонусы, набираешь очки, тратишь монеты на улучшения и бусты, выполняешь миссии ради множителя очков.

Различие между играми:
- classic: один бесконечный забег, мета = миссии + множитель до x30 + события «Мировой тур» + магазин.
- City: два режима (Endless и City Tour), «Hype» вместо уровня, коллекции Surfer + Board с токенами и апгрейдами, районы города, сезонный пасс, Trials.

## Screens

Файлы: replica/screens/surf-NN.jpg и city-NN.jpg (порядок по времени съёмки).

### Classic (S-префикс SS)

| ID | screen | how to reach | purpose | key components | states seen |
| --- | --- | --- | --- | --- | --- |
| SS01 | Ежедневные награды | модалка поверх лобби | 5 наград за дневной таймер, часть за рекламу | карточка модалки, 5 строк, кнопка Claim / Claim+Ad | первая строка доступна, остальные за рекламу |
| SS02 | Мистери-бокс «Tap to open» | после Claim | анимация открытия | куб, лучи, шапка с валютой, «Prizes» | закрыт |
| SS03 | Приз: мешок | tap по кубу | раскрытие | мешок монет, лучи | анимация |
| SS04 | Приз: «300 Coins» | tap | x3 бонус за рекламу | мешок, кнопка «Get 900 [Ad]», «Tap to continue» | итог |
| SS05 | Забег, старт | PLAY | HUD забега, погоня | пауза, x5★ счёт, счётчик монет, TOP RUN, DAILY HIGH SCORE, бусты слева (усилитель счёта ×5, фора ×4), игрок + охранник + собака | старт |
| SS06 | Забег, тоннель | в процессе | HUD позже | x10★ 005840, монеты 64, кнопка «GET» (иконка-шестерёнка со звездой) слева | середина забега |
| SS07 | Пауза + миссии | пауза | прогресс «Набор миссий 5», Word Hunt | 3 миссии с прогрессбарами, «Watch Ad: Complete now», Word Hunt (ACTION, таймер 19ч47м, +1500), QUIT / RESUME | миссии: 2042/2500, 30/30 done, 1/1 done |
| SS08 | «Play with Friends» | попап | приглашение друзей, приз Dino + портрет + 5000 монет | модалка, кнопка ADD FRIENDS | один вид |
| SS09 | Итоги забега (EN) | конец забега | счёт, монеты, награда | персонаж, плашки Score/Coins, +500 [Ad], CLAIM REWARD (таймер), баннер друзей, баннер «Get Rewards: Watch Video» (3 ключа), нижняя панель Home(11)/chevrons/PLAY | один вид |
| SS10 | Настройки (EN) | шестерёнка | | Connect Google Play / Facebook, Boombox, Music, Sound Effects, Vibration (Off), Country/Region, Language, версия | |
| SS11 | Выбор языка | Settings > Language | | список с галочкой (Русский выбран) | |
| SS12 | Настройки, низ (RU) | прокрутка | юр. и поддержка | Поддержка, Удалить аккаунт, Улучшить подбор рекламы, Условия, Политика, Юр. информация, Восстановить покупки, Доступное место | |
| SS13 | Итоги (RU, анимация) | конец забега | | то же, что SS09 | анимация персонажа |
| SS14 | Множители очков | тап по ★ в шапке | раскладка множителя | 4 строки: Задания 5/30, Постоянный 0/4, Команда, Персонаж; легенда иконок | часть закрыта «в следующем сезоне», «через 2д 9ч» |
| SS15 | «Нужны летающие доски?» | покупка доски | | иллюстрация, «У тебя есть: 17», цена 300 монет или «1 БЕСПЛАТНО» за рекламу | |
| SS16 | Магазин: монеты | иконка магазина | | сетка 3x3: 7.5k за 99₽, 40k за 449₽, 90k за 899₽ (САМОЕ ПОПУЛЯРНОЕ), 200k 1790₽, 550k 4690₽, 1.25m 9490₽; баннер «Бумбот БЕСПЛАТНО с любой покупкой / больше никакой всплывающей рекламы» | |
| SS17 | Магазин: ключи | прокрутка | | Ключи 25 449₽, 55 899₽ (популярно), 125 1790₽, 350 4690₽, 800 9490₽ | |
| SS18 | Усиления (верх) | вкладка | | Доска 300, Усилитель счёта 3000, Фора 2000, Улучшение ранца 500 | |
| SS19 | Усиления (низ) | прокрутка | | Суперкроссовки 500, Магнит 500, Двойной множитель 500, уровневые полоски в секундах | |
| SS20 | «С возвращением!» | запуск | оффлайн-доход | +500 монет, «Получить 2500 [Ad] x5 БОНУС», «Забрать» | поверх лобби с нижним меню ЗАДАНИЯ(3)/Я(2)/МАГАЗИН(1)/СОБЫТИЯ(2) |
| SS21 | События | нижняя вкладка | «Круговое путешествие» | карточка «Рекорд дня, Буэнос-Айрес», рекорд 5921, 2/6, таймер 19ч45м, «Забрать»; «Сезон завершён» + «Проверить обновления» | |
| SS22 | Магазин: предложения | вкладка Предложения | | бандл 449₽ (+50000 монет, +20 ключей, +5 звёзд), «Бум таинственных коробок» 1/10 рекламы, 3 коробки (Ежедневный подарок БЕСПЛАТНО, Таинственная 500 монет, Коробка жетонов 6 ключей), «Получить награды!», Рекламные билеты 0; вкладки Предложения / Магазин / Усиления | |

Лобби classic в данных кадрах только за модалками (SS01, SS20): видно рекорд 36 584, Top Run, охота закончена, кнопка «FREE» для коробки, нижнее меню Missions/Me/Shop/Events с бейджами, подсказка «Коснись, чтобы играть». Отдельного чистого кадра лобби нет. [?] точная компоновка лобби восстановима только частично.

### City (префикс SC)

| ID | screen | how to reach | purpose | key components | states seen |
| --- | --- | --- | --- | --- | --- |
| SC01 | Hype Conversion | первый запуск после обновления | миграция уровня в Hype | модалка, шкала 65→72→80, три иконки (колокол, стрелка вверх, кубок), «You keep all your previous progression and unlocks!», TAP TO CLOSE | |
| SC02 | Лобби / Endless | главный экран | вход в забег | аватар с уровнем (корона 100), High Score 6410, Season Pass (замок: пройти Rookie Missions), события Frostline и Shop (17д 4ч), почта, ADS, значки загрузки районов, кнопка RUN, 4 hype-звезды над RUN, нижнее меню: MISSIONS, COLLECTION, ENDLESS, CITY TOUR (NEW!), TRIALS (замок), SHOP (FREE) | |
| SC03 | Старт забега (катсцена) | RUN | погоня | охранник и собака, поезда на заднем плане | |
| SC04 | Забег, вход | сразу после | указатель SUBWAY CITY, граффити «LEVEL UP» | бегун со спины, голубые пикапы | |
| SC05 | Забег, HUD | в процессе | | пауза (жёлтая), x2,5, счёт 61, пилюля монет 0, вертикальный индикатор справа, токены-шестиугольники (Surfer/Board) | |
| SC06 | Итоги | конец забега | | шкала Hype 100, бонус +13% (кроссовок), персонаж, SCORE 124, дорожка наград 9k/15k/23k/30k (награда: 2/3/5/5 корон) | |
| SC07 | Лобби (вариант) | | то же, что SC02 | | |
| SC08 | Миссии | MISSIONS | Rookie Missions / Daily Missions | вкладки, прогресс 1→2 с призами «Miss Maia» (новый сёрфер) и «Crew Style» (скин), Mission Set I: «Pick up 100 coins» CLAIMED, «Activate board 2 times» 750 монет + 4 короны, «Pick up 2 magnets» 750 + 4 | |
| SC09 | Коллекция | COLLECTION | Surfers / Boards | вкладки, сортировка «By default», карточка Jake Lv.4 (2/4 зелёных токена, x2,5), заблокированные: Tricky, Fresh, Miss Maia, Ninja One, Yutani; ресурсы в шапке | |
| SC10 | Награды Endless | ENDLESS > награды | | High Score 6 410, ранг ROOKIE, вертикальная шкала 5k/10k/20k/30k, награды (токены + монеты, 3500 монет, корона 5), нижняя полоса рангов | |
| SC11 | Hype-шкала | иконка уровня | | вертикальная лента 70/85/100/105/125, награды (Tricky новый сёрфер, The Docks новый район, City Tour новая фича, энергетики + токены) | |

Артефакты на SC04, SC05: нижняя панель Android-скриншота и превью-миниатюра слева. К игре не относятся.

## Flows

```
F01 Забег (ядро)
    classic: лобби -> (опц. бусты: фора, усилитель счёта, доска) -> PLAY -> SS05 -> SS06 -> столкновение -> [revive за ключи или рекламу?] -> SS09/SS13 -> CLAIM REWARD
    City:    SC02 -> RUN -> SC03 -> SC04 -> SC05 -> SC06
    clicks happy path: 2 (classic: PLAY; City: RUN)
    edge: столкновение с поездом/барьером, поимка охранником, закончились ключи, пауза, сворачивание приложения
F02 Дневная награда (classic)
    SS01 -> Claim -> SS02 -> tap -> SS03 -> SS04 -> Tap to continue
    edge: часть строк только за рекламу, таймер истёк
F03 Покупка улучшения (classic)
    лобби -> Усиления SS18/SS19 -> купить за монеты -> полоска уровня заполняется
    edge: не хватает монет -> SS16 магазин
F04 Миссии -> множитель (classic)
    пауза SS07 -> выполнить 3 миссии -> набор завершён -> множитель +1 (до 30)
    edge: «Watch Ad: Complete now» мгновенно закрывает миссию
F05 Магазин и реклама
    SS22/SS16/SS17: покупка за деньги, либо рекламные билеты/ролики за ключи и монеты
F06 События (classic)
    SS21 -> «Рекорд дня» (2/6 шагов) / сезонные
F07 Прогрессия Hype (City)
    забег -> SC06 -> Hype растёт -> SC11 открывает сёрферов, районы, режимы
F08 Коллекция (City)
    SC09 -> карточка сёрфера -> токены -> апгрейд уровня (Lv.4, 2/4 токена) -> множитель x2,5
F09 Миссии (City)
    SC08 -> Rookie Missions -> набор I -> награда монеты + короны Hype
F10 Возвращение (classic)
    запуск -> SS20 (+500 монет, x5 за рекламу) -> лобби
```

## Components

| component | variants | states | used on |
| --- | --- | --- | --- |
| Кнопка действия | зелёная (Claim, Play, Buy), жёлтая (Claim reward, Run City), синяя (Home, Add friends), красная (Quit), серая (недоступно) | default, pressed, disabled(серая), с иконкой рекламы | везде |
| Кнопка «Ad» | зелёная/фиолетовая с иконкой телевизора | доступна, недоступна | SS01, SS04, SS07, SS09, SS15, SS18 |
| Модалка | с заголовком-вывеской и красной кнопкой X, широкая (магазин) и узкая | открыта, прокрутка с ползунком | SS01, SS08, SS10, SS15, SS16, SS18, SS20, SC01 |
| Шапка валют | ключи, монеты (+), доски (+), множитель ★, шестерёнка | значения, подсветка при прибавке | все меню |
| Нижнее меню | 4 вкладки (classic) / 6 вкладок (City) с бейджами-счётчиками | активная, заблокированная (замок), NEW!, FREE | лобби |
| Прогрессбар | миссия, уровень апгрейда (сегменты), шкала Hype | пусто/частично/полно, Completed ✓ | SS07, SS18, SC06, SC11 |
| Карточка товара магазина | монеты, ключи, бандл; плашка «САМОЕ ПОПУЛЯРНОЕ» | обычная, популярная | SS16, SS17, SS22 |
| Карточка сёрфера | с рангом, замком, значком загрузки | открыт, закрыт (серый силуэт), выбран (жёлтая рамка) | SC09 |
| Тайл награды | иконка + число, замок, красный бейдж «!» | заклеймлен/нет | SC10, SC11 |
| Бейдж-уведомление | красный кружок с числом | | меню |
| HUD забега | пауза, счёт+множитель, монеты, бусты слева, Top Run/Daily Score справа | | SS05, SS06, SC05 |
| Лучи + вращающаяся награда | «открой коробку» | | SS02–SS04 |

## Inferred data model

```
Player       id, nickname, avatar, coins, keys, hoverboards, stars(множитель total), hype_level(City), high_score, country, language, settings{music,sfx,haptics,boombox}
             evidence: SS09, SS10, SC02 | confidence: high
Run          id, player_id, score, coins, distance?, powerups_used[], started_at, ended_at, mode(endless|city_tour|trial), district?
             evidence: SS05, SS09, SC06 | confidence: medium (distance не показана)
Mission      id, set_no, type, target, progress, reward{coins,keys,hype}, status(active|done|claimed)
             evidence: SS07, SC08 | confidence: high
MissionSet   no, missions[3], multiplier_gain
             evidence: SS07 "Mission Set 5", SS14 "Задания 5/30" | confidence: high
Powerup      type(board|score_booster|headstart|jetpack|sneakers|magnet|double_mult), owned_count, level, price
             evidence: SS15, SS18, SS19 | confidence: high
Character    id, name, owned, level, tokens_have, tokens_need, multiplier, outfit_id
             evidence: SC09, SS08 | confidence: high (City), medium (classic)
Board        id, name, owned, level, ability
             evidence: SC09 вкладка Boards | confidence: medium (самих досок нет в кадрах)
Event        id, kind(daily_record|season|word_hunt), steps, progress, ends_at, reward
             evidence: SS07, SS21 | confidence: medium
DailyReward  slot, reward, requires_ad, available_until
             evidence: SS01 | confidence: high
ShopItem     sku, kind(coins|keys|bundle|box), amount, price_rub, badge
             evidence: SS16, SS17, SS22 | confidence: high
District     id, name, unlock_hype, downloaded
             evidence: SC02 (значки загрузки), SC11 | confidence: medium
Season       id, ends_at, pass_locked, rewards[]
             evidence: SC02, SS21 | confidence: medium
Friend       id, score? | confidence: guess (экран только предлагает добавить)
```

Relationships: Player 1-n Run, Player 1-n Mission, Player n-n Character, Player n-n Board, Player 1-n Powerup(owned), Season 1-n Mission, Event 1-n Step, District 1-n Run.

## Feature matrix

См. features.csv.

## Out of scope (cannot or should not be cloned)

- Имена, лого и персонажи SYBO (Subway Surfers, Jake, Tricky, Fresh, Yutani, Guard, Dog, Boombot, Subway City), их арты, музыка, звуки, анимации, названия районов и событий.
- Сетевой слой: друзья, облако Google Play/Facebook, лидерборды, серверные сезоны, турниры.
- Платежи через магазин Google, лутбоксы с реальными деньгами: без собственной экономической модели и юр. проверки не включать.
- Реклама и рекламные SDK: заглушки.
- Реальные данные игроков.

## Size

Screens: ~33 (22 classic + 11 City), flows 10, entities 12. Hard parts: 3D-раннер с процедурной генерацией трасс на мобильном браузере, анимации персонажа/толпы, ассет-пайплайн (своя графика), офлайн-синхронизация, антифрод экономики. Size: classic-ядро = M, City-версия = L, оба = XL (рескоупить: начать с classic-ядра).
