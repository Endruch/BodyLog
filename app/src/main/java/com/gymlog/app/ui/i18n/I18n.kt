package com.gymlog.app.ui.i18n

import com.gymlog.app.data.UserPrefs
import java.util.Locale

fun isRussian(): Boolean = UserPrefs.language.value == "ru"

fun appLocale(): Locale = if (isRussian()) Locale.forLanguageTag("ru") else Locale.ENGLISH

fun tr(s: String): String {
    if (!isRussian()) return s
    RU[s]?.let { return it }
    val t = s.trim()
    RU[t]?.let { return s.substring(0, s.indexOf(t)) + it + s.substring(s.indexOf(t) + t.length) }
    val m = EDGES.matchEntire(s) ?: return s
    val (lead, core, trail) = m.destructured
    return RU[core]?.let { lead + it + trail } ?: s
}

private val EDGES = Regex("""^([^A-Za-z]*)(.*?)([^A-Za-z]*)$""", RegexOption.DOT_MATCHES_ALL)

fun ruPlural(n: Int, one: String, few: String, many: String): String {
    val m10 = n % 10; val m100 = n % 100
    return when {
        m10 == 1 && m100 != 11 -> one
        m10 in 2..4 && m100 !in 12..14 -> few
        else -> many
    }
}

private val RU = mapOf(

    "Calendar" to "Календарь", "Workouts" to "Тренировки", "Exercises" to "Упражнения", "Analytics" to "Аналитика",
    "Settings" to "Настройки", "Back" to "Назад", "Cancel" to "Отмена", "Save" to "Сохранить", "Delete" to "Удалить",
    "Edit" to "Изменить", "Close" to "Закрыть", "Confirm" to "Подтвердить", "Add" to "Добавить", "Remove" to "Убрать",
    "Replace" to "Заменить", "Start" to "Начать", "Finish" to "Завершить", "Menu" to "Меню", "Got it" to "Понятно",
    "Import" to "Импорт", "Export" to "Экспорт", "Progress" to "Прогресс", "Workout" to "Тренировка",

    "Today:" to "Сегодня:", "Next:" to "Следующая:", "Planned ·" to "Запланировано ·", "Remove from plan" to "Убрать из плана",
    "Previous month" to "Предыдущий месяц", "Next month" to "Следующий месяц", "No workouts on" to "Нет тренировок",
    "Workout in progress - tap to resume" to "Идёт тренировка — нажмите, чтобы продолжить",
    "Workout Details" to "Детали тренировки", "Reopen workout" to "Открыть тренировку заново",
    "Delete workout?" to "Удалить тренировку?", "Delete workout" to "Удалить тренировку",
    "This will permanently delete this workout and all its sets." to "Тренировка и все её подходы будут удалены навсегда.",
    "Finish or delete the active workout before reopening this one." to "Сначала завершите или удалите текущую тренировку.",
    "Another workout is in progress" to "Уже идёт другая тренировка",

    "No workouts yet. Tap + to create one." to "Тренировок пока нет. Нажмите +, чтобы создать.",
    "No workouts yet. Create one in the Workouts tab." to "Тренировок пока нет. Создайте во вкладке «Тренировки».",
    "New Workout" to "Новая тренировка", "New workout" to "Новая тренировка", "Edit Workout" to "Изменить тренировку",
    "Create workout" to "Создать тренировку", "Workout name" to "Название тренировки", "Choose Workout" to "Выберите тренировку",
    "Freestyle" to "Свободная", "Add Exercise" to "Добавить упражнение", "Add exercise" to "Добавить упражнение",
    "No exercises. Create some in the Exercises tab first." to "Нет упражнений. Сначала создайте их во вкладке «Упражнения».",
    "Sets" to "Подходы", "Reps" to "Повторы", "Weight" to "Вес", "Distance" to "Дистанция", "Time" to "Время",
    "Duration" to "Длительность", "Seconds" to "Секунды", "Meters" to "Метры",

    "Active Workout" to "Тренировка", "Finish Workout" to "Завершить тренировку", "Finish workout?" to "Завершить тренировку?",
    "Mark this workout as complete." to "Отметить тренировку как выполненную.", "Add Set" to "Добавить подход",
    "Add set" to "Добавить подход", "Set" to "Подход", "of" to "из", "How to do it" to "Как выполнять",
    "No description yet." to "Описание пока не добавлено.", "How many reps completed?" to "Сколько повторов сделано?",
    "Easy" to "Легко", "Hard" to "Тяжело", "Incomplete" to "Не добил", "Fail" to "Провал", "Failed" to "Провал",
    "Partial" to "Частично", "Pending" to "Ожидает", "Increase weight" to "Больше вес", "Decrease weight" to "Меньше вес",
    "Increase reps" to "Больше повторов", "Decrease reps" to "Меньше повторов", "Dismiss timer" to "Убрать таймер",
    "Rest Timer" to "Таймер отдыха", "Rest Complete" to "Отдых окончен", "Rest between sets" to "Отдых между подходами",
    "Countdown during rest between sets" to "Обратный отсчёт отдыха между подходами",
    "Time to start your next set" to "Пора начинать следующий подход",
    "Finish or discard your current workout first." to "Сначала завершите или удалите текущую тренировку.",

    "No exercises yet. Tap + to add one." to "Упражнений пока нет. Нажмите +, чтобы добавить.",
    "Edit Exercise" to "Изменить упражнение", "Exercise name" to "Название упражнения", "Short description" to "Краткое описание",
    "Increment (kg)" to "Шаг веса (кг)", "Level (optional)" to "Уровень (необязательно)", "Fixed dimension" to "Фиксированный параметр",
    "Distance (m)" to "Дистанция (м)", "Distance (km)" to "Дистанция (км)", "Duration (minutes)" to "Длительность (мин)",
    "Warm-up" to "Разминка", "Calisthenics" to "Калистеника", "Stretching" to "Растяжка", "Cardio" to "Кардио",

    "Sessions:" to "Тренировок:", "Personal Best:" to "Рекорд:", "Best Distance:" to "Лучшая дистанция:", "Last:" to "Последний раз:",
    "No workout data yet for" to "Пока нет данных по упражнению",

    "Body" to "Тело", "Height" to "Рост", "Log weight" to "Записать вес", "Since" to "С", "Total" to "Всего",
    "This month" to "За месяц", "This week" to "За неделю", "Streak" to "Серия", "wk" to "нед.", "Total volume:" to "Общий тоннаж:",
    "Workouts per week, last 12 weeks" to "Тренировок в неделю, последние 12 недель", "Progress photos" to "Фото прогресса",
    "Add a photo, say once a month, to see your changes." to "Добавляйте фото, например раз в месяц, чтобы видеть изменения.",
    "Add photo" to "Добавить фото", "Compare" to "Сравнить", "Exercise progress" to "Прогресс по упражнениям",
    "Weight today" to "Вес сегодня", "Before and after" to "До и после", "Days between:" to "Прошло дней:",
    "No completed sets yet" to "Ещё нет выполненных подходов", "Workouts:" to "Тренировок:", "best distance" to "лучшая дистанция",
    "Best:" to "Рекорд:", "kg · last" to "кг · последний раз", "reps · last" to "повт. · последний раз", "workouts" to "тренировок",
    "kg" to "кг", "kg (" to "кг (", "reps" to "повт.", "reps (" to "повт. (", "cm" to "см", "m" to "м", "s" to "с",
    "y.o." to "лет", "male" to "мужской", "female" to "женский", "kg x" to "кг x", "kg · workouts" to "кг · тренировок",

    "Update available" to "Доступно обновление", "Installed" to "Установлена", "Update" to "Обновить", "Later" to "Позже",
    "Download failed. Check the internet and try again." to "Не удалось скачать. Проверьте интернет и попробуйте снова.",
    "Check for updates" to "Проверить обновления", "You have the latest version." to "У вас последняя версия.",
    "Download" to "Скачать", "Delete exercises?" to "Удалить упражнения?",
    "Deletes all exercises with their pictures. Exercises used in workouts or history are kept." to "Удаляет все упражнения с картинками. Упражнения из тренировок и истории останутся.",
    "Deleted: " to "Удалено: ", ", kept: " to ", осталось: ",
    "Exercises with descriptions and pictures. Download takes the library from GitHub Releases; importing adds new exercises and updates " to "Упражнения с описаниями и картинками. «Скачать» берёт каталог из релизов на GitHub; импорт добавляет новые упражнения и обновляет ",
    "BMI" to "ИМТ", "BMI:" to "ИМТ:", "Theme" to "Тема", "System" to "Как в системе", "Light" to "Светлая", "Dark" to "Тёмная", "Language" to "Язык",
    "Profile" to "Профиль", "Weight, kg" to "Вес, кг", "Height, cm" to "Рост, см", "Age" to "Возраст",
    "Male" to "Мужской", "Female" to "Женский", "underweight" to "недостаток веса", "normal" to "норма",
    "overweight" to "избыточный вес", "obese" to "ожирение", "Backup" to "Резервная копия",
    "Exercise library" to "Каталог упражнений",
    "Exercises with descriptions and pictures. Importing adds new exercises and updates" to "Упражнения с описаниями и картинками. Импорт добавляет новые упражнения и обновляет",
    "ones with the same name; nothing is deleted." to "совпадающие по названию; ничего не удаляется.",
    "Everything: workouts, history, plan, body weight, profile, progress photos and the" to "Всё: тренировки, история, план, вес, профиль, фото прогресса и",
    "exercises they use. Importing replaces everything on this device." to "используемые упражнения. Импорт заменяет всё на телефоне.",
    "Replace all data?" to "Заменить все данные?", "This device's" to "На телефоне", "will be replaced by the file's" to "будут заменены на",
    ". This can't be undone." to " из файла. Отменить нельзя.", "Progress exported:" to "Прогресс сохранён:",
    "Exported" to "Сохранено", "exercises" to "упражнений", "Exercises:" to "Упражнения:", "added," to "добавлено,",
    "updated" to "обновлено", "Imported" to "Загружено",
    "No file manager is available to pick a file." to "Нет файлового менеджера, чтобы выбрать файл.",
    "That file isn't a BodyLog backup." to "Это не резервная копия BodyLog.",
    "This backup was made by a newer BodyLog. Update BodyLog, then try again." to "Копия сделана новой версией BodyLog. Обновите приложение и попробуйте снова.",
    "This backup is damaged and can't be imported." to "Копия повреждена, загрузить её нельзя.",
    "Couldn't read or write the file." to "Не удалось прочитать или записать файл.",
)
