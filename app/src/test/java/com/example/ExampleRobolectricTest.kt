package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.api.GeminiManager
import com.example.data.database.AppDatabase
import com.example.data.repository.GitHubSyncManager
import com.example.data.repository.WordRepository
import com.example.data.security.SecureKeyStoreManager
import com.example.ui.viewmodel.MainViewModel
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Idiomas SRS", appName)
  }

  @Test
  fun `vault persistence, decrypt failure warning, and dialog format guard in MainViewModel`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val db = AppDatabase.getDatabase(app, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined))
    val repo = WordRepository(db.wordCardDao())

    // 1. Grava chave cifrada no cofre e valida retorno booleano + leitura limpa ao iniciar MainViewModel
    val sampleKey = "  \"Bearer sk-or-v1-sampletestkey1234\" \n "
    assertTrue(SecureKeyStoreManager.saveOpenRouterApiKey(app, sampleKey))
    GeminiManager.setRuntimeOpenRouterKey("")

    val vm = MainViewModel(app, repo)
    assertEquals("sk-or-v1-sampletestkey1234", vm.savedOpenRouterKey.value)
    assertTrue("hasUserOpenRouterKey should be true when vault key restored", vm.hasUserOpenRouterKey.value)
    assertTrue("GeminiManager should restore key from vault", GeminiManager.isApiKeyConfigured())

    // 2. Ao tentar salvar chave Gemini (AIza...), o diálogo permanece aberto com erro e não sobrescreve a chave válida
    vm.openApiKeyDialog()
    assertTrue(vm.showApiKeyDialog.value)
    vm.saveOpenRouterApiKey("AIzaSyGeminiKeyExample123")
    assertTrue("Dialog must stay open on format error", vm.showApiKeyDialog.value)
    assertTrue(vm.apiKeyDialogError.value?.contains("AIza") == true)
    assertEquals("sk-or-v1-sampletestkey1234", vm.savedOpenRouterKey.value)
    vm.dismissApiKeyDialog()

    // 3. Limpar chave remove chave pessoal, limpa savedOpenRouterKey e dispara banner visual
    vm.clearOpenRouterApiKey()
    assertEquals("", vm.savedOpenRouterKey.value)
    assertFalse(vm.hasUserOpenRouterKey.value)
    assertNotNull(vm.apiKeyFeedbackBanner.value)
    vm.dismissApiKeyFeedbackBanner()
    assertNull(vm.apiKeyFeedbackBanner.value)

    // 4. Se o ciphertext salvo estiver corrompido, MainViewModel avisa ao iniciar em vez de falhar em silêncio
    app.getSharedPreferences("yvyra_secure_vault", Context.MODE_PRIVATE)
      .edit()
      .putString("openrouter_api_key_encrypted", "SW:corrupted_base64_payload")
      .commit()
    val vmCorrupted = MainViewModel(app, repo)
    assertEquals("", vmCorrupted.savedOpenRouterKey.value)
    assertEquals(false, vmCorrupted.apiKeyTestIsSuccess.value)
    assertTrue(vmCorrupted.apiKeyTestResultMessage.value?.contains("não pôde ser decifrada") == true)
    assertEquals(false, vmCorrupted.apiKeyFeedbackBanner.value?.first)
    vmCorrupted.clearOpenRouterApiKey()

    // 5. Mantém verificação de sanitização de repo GitHub
    val parsedRepo = GitHubSyncManager.parseGitHubSource("Joaofanis/ Idiomas-SRS", "main")
    assertNotNull(parsedRepo)
    assertEquals("Joaofanis/Idiomas-SRS", parsedRepo!!.slug)
  }
}
