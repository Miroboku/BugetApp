package com.budget.app.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationParserTest {

    @Test
    fun parsesMonobankEmojiTitleWithoutMinus() {
        val tx = NotificationParser.parse(
            pkg = NotificationParser.PKG_MONO,
            title = "🚕 30.00₴",
            text = "Київське метро\nЗалишок: 1 250.50 ₴"
        )
        assertEquals(
            ParsedTx(
                amountKopecks = 3000L,
                merchant = "Київське метро",
                source = NotificationParser.SOURCE_MONO
            ),
            tx
        )
    }

    @Test
    fun parsesMonobankWithCashbackLine() {
        val tx = NotificationParser.parse(
            pkg = NotificationParser.PKG_MONO,
            title = "🛒 245.80₴",
            text = "Сільпо\nКешбек: 4.92 ₴\nБаланс: 10 500.00 ₴"
        )
        assertEquals(
            ParsedTx(
                amountKopecks = 24580L,
                merchant = "Сільпо",
                source = NotificationParser.SOURCE_MONO
            ),
            tx
        )
    }

    @Test
    fun parsesGoogleWalletNotification() {
        val tx = NotificationParser.parse(
            pkg = NotificationParser.PKG_WALLET,
            title = "GERC  *METRO-KYIV",
            text = "30,00 UAH with monobank ••9351"
        )
        assertEquals(
            ParsedTx(
                amountKopecks = 3000L,
                merchant = "GERC *METRO-KYIV",
                source = NotificationParser.SOURCE_WALLET
            ),
            tx
        )
    }

    @Test
    fun parsesPrivat24Expense() {
        val tx = NotificationParser.parse(
            pkg = NotificationParser.PKG_PRIVAT,
            title = "Privat24",
            text = "Оплата 156,50 грн. АТБ. Залишок: 4 200,00 грн"
        )
        assertEquals(
            ParsedTx(
                amountKopecks = 15650L,
                merchant = "АТБ",
                source = NotificationParser.SOURCE_PRIVAT
            ),
            tx
        )
    }

    @Test
    fun ignoresMonobankIncomeAndDeclined() {
        assertNull(
            NotificationParser.parse(
                pkg = NotificationParser.PKG_MONO,
                title = "+500.00₴",
                text = "Поповнення картки"
            )
        )
        assertNull(
            NotificationParser.parse(
                pkg = NotificationParser.PKG_MONO,
                title = "30.00₴",
                text = "Відхилено. Недостатньо коштів"
            )
        )
    }
}
