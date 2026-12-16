package com.example

import com.example.data.model.WordCard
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
}
