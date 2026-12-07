package com.budget.app.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationParserTest {

    @Test
    fun parsesPosAndNfcPayments() {
        // Згорнутий пуш monobank як на скріншоті
        assertEquals(
            ParsedTx(3000L, "Київське метро", NotificationParser.SOURCE_MONO),
            NotificationParser.parse(NotificationParser.PKG_MONO, "🚕 30.00₴", "Київське метро…")
        )

        // Важливий кейс: «Нараховано кешбек» всередині пуша про покупку НЕ має блокувати витрату!
        assertEquals(
            ParsedTx(45000L, "Сільпо", NotificationParser.SOURCE_MONO),
            NotificationParser.parse(
                NotificationParser.PKG_MONO,
                "🛒 450.00₴",
                "Сільпо\nНараховано кешбек 9.00 ₴\nЗалишок: 12 400.00 ₴"
            )
        )

        // Google Wallet (EN + UA) та Google Play Services NFC-чек
        assertEquals(
            ParsedTx(3000L, "METRO-KYIV", NotificationParser.SOURCE_WALLET),
            NotificationParser.parse(
                NotificationParser.PKG_WALLET,
                "GERC  *METRO-KYIV",
                "30,00 UAH with monobank ••9351"
            )
        )
        assertEquals(
            ParsedTx(12500L, "AROMA KAVA", NotificationParser.SOURCE_WALLET),
            NotificationParser.parse(
                NotificationParser.PKG_GMS,
                "WFP*AROMA KAVA KYIV UA",
                "125,00 ₴ за допомогою Visa ••4455"
            )
        )
    }

    @Test
    fun parsesMobileTopUpAndUtilitiesNotConfusedWithCardIncome() {
        // «Поповнення мобільного» — це ВИТРАТА, хоча містить слово «Поповнення»!
        assertEquals(
            ParsedTx(25000L, "Поповнення мобільного Київстар", NotificationParser.SOURCE_MONO),
            NotificationParser.parse(
                NotificationParser.PKG_MONO,
                "📱 250.00₴",
                "Поповнення мобільного Київстар"
            )
        )

        // Комунальний платіж
        assertEquals(
            ParsedTx(148050L, "YASNO Електроенергія", NotificationParser.SOURCE_PRIVAT),
            NotificationParser.parse(
                NotificationParser.PKG_PRIVAT,
                "Приват24",
                "Оплата 1\u202F480,50 грн. YASNO Електроенергія. Залишок: 8 120,00 грн"
            )
        )
    }

    @Test
    fun parsesAtmCashWithdrawalP2pIbanAndInstallments() {
        // Зняття готівки в банкоматі
        assertEquals(
            ParsedTx(200000L, "Зняття готівки", NotificationParser.SOURCE_PRIVAT),
            NotificationParser.parse(
                NotificationParser.PKG_PRIVAT,
                "Зняття готівки",
                "-2 000.00 грн. Банкомат. Картка *1234. Доступно: 9 000.00 грн"
            )
        )

        // Переказ на картку іншої людини з комісією в тому ж пуші
        assertEquals(
            ParsedTx(150000L, "Переказ на Коваленко О", NotificationParser.SOURCE_MONO),
            NotificationParser.parse(
                NotificationParser.PKG_MONO,
                "💸 1 500.00₴",
                "Переказ на Коваленко О.\nКомісія: 0.00 ₴\nЗалишок: 6 500.00 ₴"
            )
        )

        // Переказ за IBAN
        assertEquals(
            ParsedTx(320000L, "Переказ за реквізитами ОСББ Затишок", NotificationParser.SOURCE_MONO),
            NotificationParser.parse(
                NotificationParser.PKG_MONO,
                "📄 3 200.00₴",
                "Переказ за реквізитами ОСББ Затишок UA123456789012345678901234567"
            )
        )

        // Списання за «Покупкою частинами» / «Оплатою частинами»
        assertEquals(
            ParsedTx(185000L, "Покупка частинами Comfy (платіж 2 з 6)", NotificationParser.SOURCE_MONO),
            NotificationParser.parse(
                NotificationParser.PKG_MONO,
                "📅 1 850.00₴",
                "Покупка частинами Comfy (платіж 2 з 6)"
            )
        )
    }

    @Test
    fun parsesForeignCurrencySubscriptionsAndSingleLineBankReceipts() {
        // Іноземна валюта + гривневий еквівалент
        assertEquals(
            ParsedTx(86540L, "ChatGPT SUBSCRIPTION", NotificationParser.SOURCE_MONO),
            NotificationParser.parse(
                NotificationParser.PKG_MONO,
                "🤖 $20.00 (865.40 ₴)",
                "ChatGPT SUBSCRIPTION\nБаланс: 14 200.00 ₴"
            )
        )

        // Однорядковий пуш банку з кількома сумами (покупка + кешбек + баланс в одному рядку)
        assertEquals(
            ParsedTx(64000L, "OKKO", NotificationParser.SOURCE_PUMB),
            NotificationParser.parse(
                NotificationParser.PKG_PUMB,
                "ПУМБ",
                "Списання 640,00 грн. OKKO. Кешбек 12,80 грн. Доступно 7 360,00 грн"
            )
        )
    }

    @Test
    fun ignoresCardIncomesRefundsJarsDeclines3dsAndSystemGms() {
        // Поповнення власної картки зі знаком «+» (навіть із емодзі перед плюсом!)
        assertNull(
            NotificationParser.parse(
                NotificationParser.PKG_MONO,
                "💰 +5 000.00₴",
                "Поповнення картки від Іван П."
            )
        )
        // Зарахування без знака «+»
        assertNull(
            NotificationParser.parse(
                NotificationParser.PKG_PRIVAT,
                "Приват24",
                "Зарахування 24 000.00 грн. Виплата зарплати. Доступно: 28 000.00 грн"
            )
        )
        // Повернення коштів за товар
        assertNull(
            NotificationParser.parse(
                NotificationParser.PKG_MONO,
                "350.00₴",
                "Повернення коштів: Rozetka"
            )
        )
        // Відхилена оплата
        assertNull(
            NotificationParser.parse(
                NotificationParser.PKG_MONO,
                "🚕 30.00₴",
                "Київське метро. Відхилено: недостатньо коштів"
            )
        )
        // 3DS підтвердження (гроші ще НЕ списані)
        assertNull(
            NotificationParser.parse(
                NotificationParser.PKG_MONO,
                "Підтвердіть оплату 1 200.00 ₴",
                "Rozetka. Нікому не повідомляйте код 4821"
            )
        )
        // Внутрішня Банка monobank
        assertNull(
            NotificationParser.parse(
                NotificationParser.PKG_MONO,
                "🫙 200.00₴",
                "Поповнення банки «На авто»"
            )
        )
        // Сторонній системний пуш від Google Play Services (не NFC оплата)
        assertNull(
            NotificationParser.parse(
                NotificationParser.PKG_GMS,
                "Google Play services",
                "Backup completed"
            )
        )
    }
}
