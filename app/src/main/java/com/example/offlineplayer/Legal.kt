package com.example.offlineplayer

data class Block(val heading: String, val body: String)

const val APP_VERSION = "0.0.211 Alpha"
const val COPYRIGHT_LINE = "Все права принадлежат Dinquam Lool. 2026."

val OpenSourceBlocks = listOf(
    Block(
        "Открытый исходный код",
        "Исходный код DinqPlayer открыт. Вы можете читать его, изменять и распространять по лицензии MIT. " +
            "Код приложения доступен прямо здесь: нажмите «Посмотреть исходный код» внизу страницы."
    ),
    Block(
        "Лицензия MIT",
        """Copyright (c) 2026 Dinquam Lool

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE."""
    ),
    Block(
        "Сторонние библиотеки",
        "Приложение использует открытые библиотеки под лицензией Apache 2.0: AndroidX и Jetpack Compose (Google), " +
            "AndroidX Media3 (Google), Kotlin и kotlinx.coroutines (JetBrains), Guava (Google)."
    )
)

val TermsBlocks = listOf(
    Block(
        "Бесплатно и без регистрации",
        "DinqPlayer — бесплатное приложение. Регистрация, вход в аккаунт, покупки и подписки не нужны. " +
            "Лицензионный ключ и активация не требуются: проект самостоятельный."
    ),
    Block(
        "Данные не собираются",
        "Приложение не собирает, не хранит на серверах и не передаёт никакие данные о вас. У приложения нет разрешения " +
            "на доступ в интернет, поэтому технически оно не может ничего отправлять. Приложение работает полностью " +
            "локально на вашем телефоне и не подключается ни к каким серверам."
    ),
    Block(
        "Что хранится на телефоне",
        "Список отсеянных треков, плейлисты, «Избранное», тема, фон, имя, аватарка, свои обложки, названия, субтитры, " +
            "порядок треков и остальные настройки хранятся только в памяти приложения на вашем устройстве. " +
            "При удалении приложения эти данные удаляются."
    ),
    Block(
        "Доступы",
        "Доступ к аудиофайлам нужен только для того, чтобы найти и проиграть вашу музыку. Файлы не изменяются, " +
            "не копируются и никуда не отправляются. Доступ к уведомлениям нужен, чтобы управлять музыкой в фоне."
    ),
    Block(
        "Ваши обязательства",
        "Используйте приложение только для музыки, которую вы вправе слушать. Вы сами отвечаете за файлы, " +
            "которые проигрываете, и за изображения, которые выбираете для фона и аватарки."
    ),
    Block(
        "Альфа-версия",
        "Приложение находится на стадии альфа-тестирования и предоставляется «как есть». Возможны ошибки."
    )
)

val RightsBlocks = listOf(
    Block(
        "Об авторе",
        "DinqPlayer создаёт и развивает один человек — Dinquam Lool. Это личный некоммерческий проект: " +
            "приложение бесплатное, без рекламы, покупок и подписок."
    ),
    Block(
        "Права на приложение",
        "DinqPlayer — самостоятельный проект. Все права на приложение принадлежат Dinquam Lool. " +
            "Исходный код открыт и распространяется по лицензии MIT (см. раздел Open Source)."
    )
)
