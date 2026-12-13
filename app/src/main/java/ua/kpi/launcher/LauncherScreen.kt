package ua.kpi.launcher

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private data class PracticalWork(
    val number: Int?,
    val title: String,
    val topic: String,
    val activity: Class<*>
)

private val firstWork = listOf(
    PracticalWork(
        1, "Перші екрани", "Текст, кнопка, стан і анімація",
        ua.kpi.practical_example_1.MainActivity::class.java
    ),
    PracticalWork(
        2, "Розрахунок енергоспоживання", "Поля введення, потужність, економія, вартість",
        ua.kpi.practical_example_2.MainActivity::class.java
    ),
    PracticalWork(
        3, "Панель керування освітленням", "Зображення, режими, картка стану",
        ua.kpi.practical_example_3.MainActivity::class.java
    ),
    PracticalWork(
        4, "Вхід і реєстрація", "Форми, пароль, перевірка даних",
        ua.kpi.practical_example_4.MainActivity::class.java
    ),
    PracticalWork(
        null, "Основи Jetpack Compose", "Додатковий розділ: composable-функції, layout, текст, зображення, кнопки",
        ua.kpi.practical_example_11.basics.ComposeBasicsActivity::class.java
    )
)

private val secondWork = listOf(
    PracticalWork(
        5, "Меню та навігація", "Головне меню, Navigation Compose, нижня панель",
        ua.kpi.practical_example_5.MainActivity::class.java
    ),
    PracticalWork(
        6, "Форми та валідація", "Форма світильника, помилки, діалог результату",
        ua.kpi.practical_example_6.MainActivity::class.java
    ),
    PracticalWork(
        7, "MVVM", "ViewModel, StateFlow, LiveData, панель керування",
        ua.kpi.practical_example_7.MainActivity::class.java
    ),
    PracticalWork(
        8, "Room і повна система", "База даних, CRUD, журнал вимірювань",
        ua.kpi.practical_example_8.MainActivity::class.java
    )
)

private val thirdWork = listOf(
    PracticalWork(
        9, "Repository і Data Source", "Шари даних, кеш Room, відкат змін",
        ua.kpi.practical_example_9.MainActivity::class.java
    ),
    PracticalWork(
        10, "REST API: Retrofit і Gson", "HTTP-запити, JSON, імітований сервер",
        ua.kpi.practical_example_10.MainActivity::class.java
    ),
    PracticalWork(
        11, "JWT-автентифікація", "Вхід, токени, ролі, автоматичне оновлення",
        ua.kpi.practical_example_11.MainActivity::class.java
    ),
    PracticalWork(
        12, "Помилки мережевих запитів", "Повідомлення, повтори, офлайн-режим, симулятор",
        ua.kpi.practical_example_12.MainActivity::class.java
    )
)

private val fourthWork = listOf(
    PracticalWork(
        13, "Flow і Coroutines", "Потоки телеметрії, оператори Flow, паралельні запити",
        ua.kpi.practical_example_13.MainActivity::class.java
    ),
    PracticalWork(
        14, "LazyColumn і карта станцій", "Динамічні списки, групування, мітки на карті",
        ua.kpi.practical_example_14.MainActivity::class.java
    ),
    PracticalWork(
        15, "Пошук, фільтри, сортування", "Debounce-пошук, чіпи, діапазони, пресети",
        ua.kpi.practical_example_15.MainActivity::class.java
    ),
    PracticalWork(
        16, "GPS і карти", "Дозволи, позиція, найближча станція, геозони",
        ua.kpi.practical_example_16.MainActivity::class.java
    )
)

private val fifthWork = listOf(
    PracticalWork(
        17, "Датчики", "Температура, напруга, струм і світло, пороги, керування станцією",
        ua.kpi.practical_example_17.MainActivity::class.java
    ),
    PracticalWork(
        18, "Сповіщення", "Локальні сповіщення, push-канали, нагадування, дії",
        ua.kpi.practical_example_18.MainActivity::class.java
    ),
    PracticalWork(
        19, "Графіки й діаграми", "MPAndroidChart і власні Canvas-графіки енергоспоживання",
        ua.kpi.practical_example_19.MainActivity::class.java
    ),
    PracticalWork(
        20, "Компоненти для датчиків", "Стрілки, термометр, рівень, компас, люксметр",
        ua.kpi.practical_example_20.MainActivity::class.java
    )
)

private val sixthWork = listOf(
    PracticalWork(
        21, "Анімація в Compose", "animate*AsState, AnimatedContent, Transition, лабораторія анімації",
        ua.kpi.practical_example_21.MainActivity::class.java
    ),
    PracticalWork(
        22, "CSV і JSON", "Експорт, імпорт, перевірка даних, статистика колонок",
        ua.kpi.practical_example_22.MainActivity::class.java
    ),
    PracticalWork(
        23, "Фото і документи", "Камера, галерея, документи, сховище вкладень станцій",
        ua.kpi.practical_example_23.MainActivity::class.java
    ),
    PracticalWork(
        24, "PDF-звіти", "Генерація PDF, сторінки, таблиці, діаграми, перегляд",
        ua.kpi.practical_example_24.MainActivity::class.java
    ),
    PracticalWork(
        25, "Тестування", "Самоперевірка застосунку, unit-тести та UI-тести",
        ua.kpi.practical_example_25.MainActivity::class.java
    ),
    PracticalWork(
        26, "Моніторинг ресурсів", "CPU, пам'ять, батарея, мережа, адаптивний інтерфейс",
        ua.kpi.practical_example_26.MainActivity::class.java
    ),
    PracticalWork(
        27, "Реліз і презентація", "Збірка, чекліст, Play Market, слайди проєкту",
        ua.kpi.practical_example_27.MainActivity::class.java
    )
)

@Composable
fun LauncherScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Система освітлення з IoT",
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = "Оберіть практичну роботу. У кожній є три рівні: базовий, середній, просунутий.",
            style = MaterialTheme.typography.bodyLarge
        )

        SectionTitle("Перша робота · заняття 1-4")
        firstWork.forEach { WorkCard(it) }

        SectionTitle("Друга робота · заняття 5-8")
        secondWork.forEach { WorkCard(it) }

        SectionTitle("Третя робота · заняття 9-12")
        thirdWork.forEach { WorkCard(it) }

        SectionTitle("Четверта робота · заняття 13-16")
        fourthWork.forEach { WorkCard(it) }

        SectionTitle("П'ята робота · заняття 17-20")
        fifthWork.forEach { WorkCard(it) }

        SectionTitle("Шоста робота · заняття 21-27")
        sixthWork.forEach { WorkCard(it) }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
private fun WorkCard(work: PracticalWork) {
    val context = LocalContext.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { context.startActivity(Intent(context, work.activity)) }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = if (work.number != null) "ПЗ №${work.number} - ${work.title}" else "Додатково - ${work.title}",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = work.topic,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
