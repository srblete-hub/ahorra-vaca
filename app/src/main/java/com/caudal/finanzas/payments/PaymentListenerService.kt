package com.caudal.finanzas.payments

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.caudal.finanzas.data.Expense
import com.caudal.finanzas.domain.Classifier
import com.caudal.finanzas.data.FinanceDatabase
import com.caudal.finanzas.data.Prefs
import com.caudal.finanzas.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Lee las notificaciones de Google Wallet y de las apps de bancos. Cuando una es un pago con
 * tarjeta, lo apunta como gasto y lo descuenta de la cuenta elegida. Nada sale del móvil.
 */
class PaymentListenerService : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val settings = Prefs.get(this).settings.value
        if (!settings.cardPayments || sbn.packageName == packageName) return
        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val pkg = sbn.packageName
        // Correo, mensajería y redes: nunca son un pago (aunque leas avisos de cualquier app).
        if (pkg in PaymentParser.NEVER_APPS) return
        val wallet = PaymentParser.WALLET_APPS[pkg]
        val appName = wallet ?: PaymentParser.BANK_APPS[pkg] ?: if (settings.cardAnyApp) pkg else return

        val title = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = (n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: n.extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()
        // Bizum (recibido o enviado) desde el aviso del banco, sin conectar el banco.
        if (wallet == null) BizumParser.parse(title, text)?.let { b ->
            if (PaymentParser.signature(b.raw) in settings.ignoredPayments) return
            scope.launch { PaymentRecorder.recordBizum(applicationContext, b, appName) }
            return
        }
        // La nómina de YouTube: transferencia de Google Ireland de más de 100 € del 21 al 24.
        if (wallet == null && !PaymentParser.looksLikeEmail(title, text)) {
            val full = listOfNotNull(title, text).joinToString(" ")
            val amount = PaymentParser.firstAmount(full)
            if (amount != null && com.caudal.finanzas.domain.YouTubeIncome.matches(full, amount, LocalDate.now())) {
                scope.launch { PaymentRecorder.recordYouTube(applicationContext, amount) }
                return
            }
        }
        // Una devolución del banco o de la cartera: es dinero que vuelve, se apunta como ingreso.
        if (!PaymentParser.looksLikeEmail(title, text) && (wallet != null || PaymentParser.BANK_APPS.containsKey(pkg))) {
            PaymentParser.parseRefund(title, text)?.let { r ->
                if (PaymentParser.signature(r.raw) in settings.ignoredPayments) return
                scope.launch { PaymentRecorder.recordRefund(applicationContext, r) }
                return
            }
        }
        val payment = PaymentParser.parse(title, text, isWallet = wallet != null) ?: return
        // Avisos que marcaste como "no era un pago": no se vuelven a apuntar.
        if (PaymentParser.signature(payment.raw) in settings.ignoredPayments) return

        scope.launch { PaymentRecorder.record(applicationContext, payment, appName) }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        fun hasAccess(context: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }
}

object PaymentRecorder {
    /** Un Bizum: si lo recibes, ingreso en la cuenta de la tarjeta; si lo envías, gasto con la categoría del concepto. */
    suspend fun recordBizum(context: Context, b: Bizum, appName: String, now: Long = System.currentTimeMillis()) {
        val settings = Prefs.get(context).settings.value
        val dao = FinanceDatabase.get(context).dao()
        val accountId = settings.cardAccountId.takeIf { id -> id != Settings.NONE && dao.accounts().first().any { it.id == id } }
        val who = b.person ?: "alguien"
        val note = (if (b.incoming) "Bizum de $who" else "Bizum a $who") + (b.concept?.let { " · $it" } ?: "")
        if (b.incoming) {
            // Mismo Bizum avisado dos veces en un minuto: solo uno.
            if (dao.incomes().first().any { kotlin.math.abs(it.amount - b.amount) < 0.005 && it.note == note && now - it.createdAt < 60_000 }) return
            dao.saveIncome(com.caudal.finanzas.data.Income(sourceId = null, amount = b.amount, note = note, epochDay = LocalDate.now().toEpochDay(), accountId = accountId, createdAt = now))
            return
        }
        if (dao.recentCardPayments(b.amount, now - 60_000) > 0) return
        val categories = dao.categories().first()
        val tag = b.concept?.let { Classifier.guess(it) } ?: Classifier.classify(note, dao.allExpenses().first())
        val categoryId = Classifier.bucketFor(tag, categories) ?: categories.firstOrNull { !it.isSavings }?.id ?: return
        dao.saveExpense(
            Expense(
                categoryId = categoryId, amount = b.amount, note = note, epochDay = LocalDate.now().toEpochDay(), accountId = accountId,
                fromCard = true, sourceApp = "$appName · Bizum", createdAt = now, tag = tag.name, rawText = b.raw.take(300),
            ),
        )
        Notifier.checkAfterPayment(context, lastNote = note, lastAmount = b.amount, lastTag = tag)
    }

    private const val DUPLICATE_WINDOW_MS = 3 * 60_000L

    /** Nómina de YouTube (Google Ireland): ingreso enlazado a la fuente de YouTube, sin repetir el mismo aviso. */
    suspend fun recordYouTube(context: Context, amount: Double, now: Long = System.currentTimeMillis()) {
        val dao = FinanceDatabase.get(context).dao()
        val source = com.caudal.finanzas.domain.YouTubeIncome.source(dao.incomeSources().first())
        val month = java.time.YearMonth.now()
        if (source != null && dao.incomes().first().any { it.sourceId == source.id && java.time.YearMonth.from(LocalDate.ofEpochDay(it.epochDay)) == month }) return
        val settings = Prefs.get(context).settings.value
        val accountId = source?.accountId ?: settings.cardAccountId.takeIf { id -> id != Settings.NONE && dao.accounts().first().any { it.id == id } }
        dao.saveIncome(com.caudal.finanzas.data.Income(sourceId = source?.id, amount = amount, note = source?.name ?: "YouTube", epochDay = LocalDate.now().toEpochDay(), accountId = accountId, createdAt = now))
    }

    /** Devolución: ingreso en la cuenta de la tarjeta ("Devolución · Amazon"), sin repetir el mismo aviso. */
    suspend fun recordRefund(context: Context, r: DetectedPayment, now: Long = System.currentTimeMillis()) {
        val settings = Prefs.get(context).settings.value
        if (!r.currency.equals(settings.currency, ignoreCase = true)) return
        val dao = FinanceDatabase.get(context).dao()
        val note = "Devolución" + (r.merchant?.let { " · $it" } ?: "")
        if (dao.incomes().first().any { kotlin.math.abs(it.amount - r.amount) < 0.005 && it.note == note && now - it.createdAt < 10 * 60_000 }) return
        val accountId = settings.cardAccountId.takeIf { id -> id != Settings.NONE && dao.accounts().first().any { it.id == id } }
        dao.saveIncome(com.caudal.finanzas.data.Income(sourceId = null, amount = r.amount, note = note, epochDay = LocalDate.now().toEpochDay(), accountId = accountId, createdAt = now))
    }

    /** Devuelve el gasto apuntado, o null si se descartó (otra moneda o repetido). */
    suspend fun record(context: Context, payment: DetectedPayment, appName: String, now: Long = System.currentTimeMillis()): Expense? {
        val settings = Prefs.get(context).settings.value
        if (!payment.currency.equals(settings.currency, ignoreCase = true)) return null
        val dao = FinanceDatabase.get(context).dao()
        if (dao.recentCardPayments(payment.amount, now - DUPLICATE_WINDOW_MS) > 0) return null
        // Si es el cargo de un recibo que la app ya descontó sola (mismo importe, últimos 3 días), no se apunta otra vez.
        val since = LocalDate.now().minusDays(3).toEpochDay()
        if (dao.allExpenses().first().any { it.billId != null && it.epochDay >= since && kotlin.math.abs(it.amount - payment.amount) <= maxOf(0.05, it.amount * 0.1) }) return null

        val categories = dao.categories().first()
        // Se clasifica solo: por cómo clasificaste ese comercio antes o por palabras clave.
        val note = payment.merchant ?: "Pago con tarjeta"
        val tag = Classifier.classify(note, dao.allExpenses().first())
        val categoryId = Classifier.bucketFor(tag, categories)
            ?: categories.firstOrNull { it.id == settings.cardCategoryId }?.id
            ?: categories.firstOrNull { !it.isSavings }?.id
            ?: categories.firstOrNull()?.id
            ?: return null
        val accountId = settings.cardAccountId.takeIf { id -> id != Settings.NONE && dao.accounts().first().any { it.id == id } }

        val expense = Expense(
            categoryId = categoryId,
            amount = payment.amount,
            note = note,
            epochDay = LocalDate.now().toEpochDay(),
            accountId = accountId,
            fromCard = true,
            sourceApp = appName,
            createdAt = now,
            tag = tag.name,
            rawText = payment.raw.take(300),
        )
        dao.saveExpense(expense)
        // Aviso de gasto grande (umbral que eliges en Ajustes).
        if (settings.largeAlert > 0 && payment.amount >= settings.largeAlert) {
            val fmt = java.text.NumberFormat.getCurrencyInstance(java.util.Locale.forLanguageTag("es-ES")).apply { currency = java.util.Currency.getInstance(settings.currency) }
            Notifier.show(context, com.caudal.finanzas.domain.LimitAlert("large-$now", "Gasto grande: ${fmt.format(payment.amount)}", "${com.caudal.finanzas.domain.Merchants.clean(note)} · apuntado en ${tag.label}. Si no lo reconoces, revísalo.", true))
        }
        Notifier.checkAfterPayment(context, lastNote = com.caudal.finanzas.domain.Merchants.clean(note), lastAmount = payment.amount, lastTag = tag)
        return expense
    }
}
