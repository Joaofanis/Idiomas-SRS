package com.example

import com.example.data.model.WordCard
import com.example.data.repository.GitHubSyncManager
import com.example.data.repository.WordBackupHelper
import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun backupJsonRoundtrip_preservesSrsAndExampleSentence() {
    val cards = listOf(
      WordCard(
        id = 42,
        word = "Resilient",
        translation = "Resiliente",
        pronunciation = "Ri-zí-li-ent",
        category = "Qualidades",
        origin = "Inglês",
        culturalContext = "Capacidade de adaptação.",
        isUserAdded = true,
        difficulty = 2,
        easinessFactor = 2.6f,
        intervalDays = 6,
        repetitions = 3,
        nextReviewTimestamp = 1765000000000L,
        exampleSentence = "She remained resilient during the challenge.",
        exampleTranslation = "Ela permaneceu resiliente durante o desafio."
      )
    )

    val json = WordBackupHelper.serializeFullBackupToJson(cards)
    val restored = WordBackupHelper.parseBackupFromJson(json)

    assertEquals(1, restored.size)
    assertEquals(0, restored[0].id)
    assertEquals("Resilient", restored[0].word)
    assertEquals(3, restored[0].repetitions)
    assertEquals(6, restored[0].intervalDays)
    assertEquals("She remained resilient during the challenge.", restored[0].exampleSentence)
    assertEquals("Ela permaneceu resiliente durante o desafio.", restored[0].exampleTranslation)
  }

  @Test
  fun githubSync_parsesRepoSlugUrlAndCatalogJson() {
    val fromSlug = GitHubSyncManager.parseGitHubSource("joaofanis/Idiomas-SRS", "main")
    assertNotNull(fromSlug)
    assertEquals("joaofanis", fromSlug!!.owner)
    assertEquals("Idiomas-SRS", fromSlug.repo)
    assertEquals("main", fromSlug.branch)

    val fromUrl = GitHubSyncManager.parseGitHubSource("https://github.com/joaofanis/Idiomas-SRS.git", "dev")
    assertNotNull(fromUrl)
    assertEquals("joaofanis", fromUrl!!.owner)
    assertEquals("Idiomas-SRS", fromUrl.repo)
    assertEquals("dev", fromUrl.branch)

    val catalogJson = """
      {
        "catalogVersion": 2,
        "words": [
          {
            "word": "Insight",
            "translation": "Percepção",
            "origin": "Inglês",
            "category": "Trabalho",
            "exampleSentence": "That was a helpful insight.",
            "exampleTranslation": "Essa foi uma percepção útil."
          }
        ]
      }
    """.trimIndent()
    val entries = GitHubSyncManager.parseVocabularyEntries(catalogJson)
    assertEquals(1, entries.size)
    assertEquals("Insight", entries[0].word)
    assertEquals("Percepção", entries[0].translation)
    assertEquals(false, entries[0].isUserAdded)

    val apkUrl = GitHubSyncManager.resolveApkDownloadUrl(
      apkUrlOrPath = "releases/Idiomas-SRS-v1.0.apk",
      owner = "joaofanis",
      repo = "Idiomas-SRS",
      branch = "main"
    )
    assertEquals("https://github.com/joaofanis/Idiomas-SRS/raw/main/releases/Idiomas-SRS-v1.0.apk", apkUrl)
  }
}
