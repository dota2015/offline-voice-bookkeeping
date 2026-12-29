package com.yimi.ledger.di

import android.content.Context
import com.yimi.ledger.asr.SherpaOnnxAsrEngine
import com.yimi.ledger.audio.AudioCapture
import com.yimi.ledger.backup.WebDavClient
import com.yimi.ledger.data.SettingsStore
import com.yimi.ledger.data.db.AppDatabase
import com.yimi.ledger.data.repo.LedgerBooks
import com.yimi.ledger.data.repo.TransactionRepository
import com.yimi.ledger.llama.LlamaBridge
import com.yimi.ledger.llama.ModelLifecycleManager
import com.yimi.ledger.models.ModelManager
import com.yimi.ledger.models.ModelPaths
import com.yimi.ledger.nlp.DateReferenceBuilder
import com.yimi.ledger.nlp.L2SemanticParser
import com.yimi.ledger.nlp.ParsePipeline
import com.yimi.ledger.nlp.SelfTestController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database = AppDatabase.get(appContext)
    val books = LedgerBooks(database)
    val repository = TransactionRepository(
        dao = database.transactionDao(),
        accountDao = database.accountDao(),
        currencyLookup = { database.currencyDao().getAll() },
    )
    val settings = SettingsStore(appContext)
    val modelManager = ModelManager(appContext)
    val asr = SherpaOnnxAsrEngine(appContext)
    val ocr = com.yimi.ledger.ocr.MlKitOcrEngine(appContext)
    val llama = LlamaBridge()
    val cloudLlm = com.yimi.ledger.nlp.CloudLlmClient()
    val lifecycle = ModelLifecycleManager(llama, appScope)
    val dates = DateReferenceBuilder()
    val pipeline = ParsePipeline(
        l2 = L2SemanticParser(lifecycle, dates = dates),
        lifecycle = lifecycle,
        llama = llama,
        llmModelFile = { ModelPaths.llmModel(appContext) },
        categoryProvider = { books.categories() },
        usageObjectProvider = { (listOf("自己") + books.usageObjects().map { it.name }).distinct() },
        cloudLlm = cloudLlm,
        parserSettingsProvider = { settings.settings.first() },
        ocrEngine = ocr,
        imageEncoder = { com.yimi.ledger.backup.ReceiptStore.encodeJpegForVision(appContext, it) },
    )
    val selfTest = SelfTestController(appScope, pipeline)
    val webDav = WebDavClient()

    fun newAudioCapture() = AudioCapture()
}
