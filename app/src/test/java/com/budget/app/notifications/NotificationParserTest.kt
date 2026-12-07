package com.budget.app.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationParserTest {

    @Test
    fun parsesMonobankCollapsedAndExpandedFormats() {
        // Згорнутий пуш як на скріншоті: «🚕 30.00₴» / «Київське метро…»
        assertEquals(
            ParsedTx(3000L, "Київське метро", NotificationParser.SOURCE_MONO),
            NotificationParser.parse(
                pkg = NotificationParser.PKG_MONO,
                title = "🚕 30.00₴",
                text = "Київське метро…"
            )
        )

        // Розгорнутий пуш з кешбеком та балансом
        assertEquals(
            ParsedTx(24580L, "Сільпо", NotificationParser.SOURCE_MONO),
            NotificationParser.parse(
                pkg = NotificationParser.PKG_MONO,
                title = "🛒 245.80₴",
                text = "Сільпо\nКешбек: 4.92 ₴\nБаланс: 10 500.00 ₴"
            )
        )

        // Зворотний варіант: магазин у заголовку, сума в тексті без «-» і без слова «оплата»
        assertEquals(
            ParsedTx(18900L, "АТБ-Маркет", NotificationParser.SOURCE_MONO),
            NotificationParser.parse(
                pkg = NotificationParser.PKG_MONO,
                title = "🛒 АТБ-Маркет",
                text = "189.00 ₴\nЗалишок: 8 311.00 ₴"
            )
        )
    }

    @Test
    fun parsesForeignCurrencySubscriptionWithUahEquivalent() {
        // Підписка у валюті з гривневим списанням у дужках: «$4.99 (212.50 ₴)»
        assertEquals(
            ParsedTx(21250L, "Spotify", NotificationParser.SOURCE_MONO),
            NotificationParser.parse(
                pkg = NotificationParser.PKG_MONO,
                title = "🎵 $4.99 (212.50 ₴)",
                text = "Spotify\nЗалишок: 5 100.00 ₴"
            )
        )
    }

    @Test
    fun parsesP2pCardTransferOut() {
        assertEquals(
            ParsedTx(50000L, "Переказ на Іван П", NotificationParser.SOURCE_MONO),
            NotificationParser.parse(
                pkg = NotificationParser.PKG_MONO,
                title = "💸 500.00₴",
                text = "Переказ на Іван П."
            )
        )
    }

    @Test
    fun parsesGoogleWalletEnglishAndUkrainianAndStripsAcquirerPrefix() {
        // Англійський інтерфейс Google Wallet (зі скріншоту) + очищення префікса «GERC *»
        assertEquals(
            ParsedTx(3000L, "METRO-KYIV", NotificationParser.SOURCE_WALLET),
            NotificationParser.parse(
                pkg = NotificationParser.PKG_WALLET,
                title = "GERC  *METRO-KYIV",
                text = "30,00 UAH with monobank ••9351"
            )
        )

        // Український інтерфейс Google Гаманця + префікс «LIQPAY*»
        assertEquals(
            ParsedTx(42000L, "ROZETKA", NotificationParser.SOURCE_WALLET),
            NotificationParser.parse(
                pkg = NotificationParser.PKG_WALLET,
                title = "LIQPAY*ROZETKA",
                text = "420,00 ₴ за допомогою Картка ••1234"
            )
        )
    }

    @Test
    fun parsesPrivat24AndOtherUkrainianBanksVariousFormats() {
        // Класичний Privat24 зі словом «Оплата»
        assertEquals(
            ParsedTx(15650L, "АТБ", NotificationParser.SOURCE_PRIVAT),
            NotificationParser.parse(
                pkg = NotificationParser.PKG_PRIVAT,
                title = "Privat24",
                text = "Оплата 156,50 грн. АТБ. Залишок: 4 200,00 грн"
            )
        )

        // Privat24 без слів «оплата/списання» і без мінуса (сума в заголовку або з карткою)
        assertEquals(
            ParsedTx(8500L, "Novus", NotificationParser.SOURCE_PRIVAT),
            NotificationParser.parse(
                pkg = NotificationParser.PKG_PRIVAT,
                title = "85.00 грн",
                text = "Novus\nКартка *4512\nДоступно: 12 300.00 грн"
            )
        )

        // ПУМБ / Sense Bank формат без мінуса з «Картка *1234»
        assertEquals(
            ParsedTx(31000L, "OKKO", NotificationParser.SOURCE_PUMB),
            NotificationParser.parse(
                pkg = NotificationParser.PKG_PUMB,
                title = "ПУМБ",
                text = "310,00 UAH OKKO\nКартка *7788\nБаланс: 9 400,00 UAH"
            )
        )
    }

    @Test
    fun ignoresIncomesRefundsJarsDeclines3dsAndPromos() {
        // Поповнення зі знаком «+»
        assertNull(
            NotificationParser.parse(
                pkg = NotificationParser.PKG_MONO,
                title = "+500.00₴",
                text = "Від Олена К."
            )
        )
        // Зарахування без знака «+»
        assertNull(
            NotificationParser.parse(
                pkg = NotificationParser.PKG_PRIVAT,
                title = "Privat24",
                text = "Зарахування 15 000.00 грн. Зарплата"
            )
        )
        // Повернення коштів
        assertNull(
            NotificationParser.parse(
                pkg = NotificationParser.PKG_MONO,
                title = "350.00₴",
                text = "Повернення: Rozetka"
            )
        )
        // Відхилена оплата / недостатньо коштів
        assertNull(
            NotificationParser.parse(
                pkg = NotificationParser.PKG_MONO,
                title = "🚕 30.00₴",
                text = "Київське метро. Відхилено: недостатньо коштів"
            )
        )
        // Підтвердження 3DS / інтернет-оплати (ще не списання!)
        assertNull(
            NotificationParser.parse(
                pkg = NotificationParser.PKG_MONO,
                title = "Підтвердіть оплату 1 200.00 ₴",
                text = "Rozetka. Нікому не повідомляйте код"
            )
        )
        // Внутрішнє поповнення Банки monobank
        assertNull(
            NotificationParser.parse(
                pkg = NotificationParser.PKG_MONO,
                title = "🫙 200.00₴",
                text = "Поповнення банки «На відпустку»"
            )
        )
        // Інформаційний пуш лише про баланс або кредитний ліміт
        assertNull(
            NotificationParser.parse(
                pkg = NotificationParser.PKG_MONO,
                title = "monobank",
                text = "Кредитний ліміт збільшено до 50 000 ₴"
            )
        )
    }
}
