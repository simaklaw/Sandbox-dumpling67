# Компоненты (спецификации)

Размеры в пикселях экрана 1080×2340 (портрет). Значения измерены на глаз по скриншотам и округлены, при сборке сверять с `tokens.json`. Все иконки и иллюстрации — свои или из открытых наборов (Lucide, Phosphor, Tabler), без трассировки оригиналов.

ActionButton
  variants  action (зелёная: Claim/Play/Buy), accent (жёлтая: Run/Claim reward), info (синяя: Home/Add friends), danger (красная: Quit), disabled (серая)
  sizes     md 120px высота, lg 150px (PLAY/RUN)
  states    default, pressed (сдвиг вниз на 4px, тень пропадает), disabled, loading
  tokens    bg по роли, текст on-*, radius md, тень button, шрифт btn
  a11y      настоящий <button>, видимый focus-ring, цена или награда в тексте кнопки, не только иконкой
  used on   SS01, SS04, SS09, SS15, SC02, SC08

AdButton (кнопка «за рекламу»)
  variants  с иконкой телевизора справа, значок «Ad» в углу
  states    доступна, недоступна (серая), загрузка
  note      в клоне это заглушка AdProvider; по умолчанию награда выдаётся сразу без просмотра, пока нет рекламной сети
  used on   SS01, SS04, SS07, SS09, SS15, SS18, SS20

Modal
  variants  narrow (≈840px), wide (магазин), fullscreen (События)
  parts     заголовок-вывеска сверху, красная круглая кнопка закрытия справа сверху, контент с вертикальной прокруткой и тонким ползунком
  states    открыта, закрывается тапом по X, по фону не закрывается при награде
  tokens    surface-raised, radius lg, shadow pop
  a11y      фокус внутри модалки, Esc/назад закрывает, aria-modal
  used on   SS01, SS08, SS10, SS11, SS15, SS16, SS18, SS20, SC01

TopBar (шапка валют)
  parts     ключи, монеты (кнопка «+»), доски (кнопка «+»), множитель ★ (тап открывает панель множителей), шестерёнка
  states    значения, анимация прибавки, нулевые значения
  used on   все экраны меню

BottomNav
  variants  classic: 4 вкладки (Задания, Я, Магазин, События) + бейджи; City: 6 вкладок (Missions, Collection, Endless, City Tour, Trials, Shop) + NEW!/FREE/замок
  states    active (поднята, крупнее), inactive, locked, badge
  used on   лобби SS01/SS20, SC02

RunHUD
  parts     пауза (слева сверху, 120px), счёт + множитель (сверху справа), счётчик монет (под счётом), бусты слева (иконка + количество), справа Top Run и Daily High Score (classic) или вертикальный индикатор (City)
  rules     не перекрывает центральную полосу, safe-area сверху и справа
  used on   SS05, SS06, SC05

ProgressBar
  variants  mission (прогресс X/Y), upgrade (сегменты по уровням, подпись в секундах), hype (вертикальная шкала с отметками)
  states    пусто, частично, полно + галочка Completed
  used on   SS07, SS18, SS19, SC06, SC10, SC11

MissionRow
  parts     иконка, текст условия, прогрессбар, справа награда или «Complete now [Ad]» или «Completed ✓»
  used on   SS07, SC08

ShopCard
  variants  coins, keys, bundle, mystery box; плашка «САМОЕ ПОПУЛЯРНОЕ» сверху справа
  parts     иллюстрация, количество, цена
  grid      3 колонки
  used on   SS16, SS17, SS22

RewardTile
  parts     иконка предмета, число, замок/галочка, красный бейдж «!» для непризнанной награды
  used on   SC10, SC11, SS01

CharacterCard (City)
  states    owned (цветная, рамка выбора жёлтая, Lv.N, токены 2/4, множитель), locked (серый силуэт, замок), downloadable (значок загрузки)
  used on   SC09

Badge
  variants  красный кружок с числом, NEW!, FREE, замок
  used on   меню

RewardReveal (анимация награды)
  steps     коробка вращается на лучах → «Tap to open» → предмет → итог + опциональный x3 бонус → «Tap to continue»
  used on   SS02–SS04

Toast / Empty states (в оригиналах не видны, нужны в клоне)
  empty     нет событий («Сезон завершён», кнопка проверить обновления) [S SS21]
  error     нет рекламы, нет сохранения, нет связи
