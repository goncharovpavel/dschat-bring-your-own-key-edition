package dev.chungjungsoo.gptmobile.presentation.ui.chat

import dev.chungjungsoo.gptmobile.data.ModelConstants
import dev.chungjungsoo.gptmobile.data.database.entity.MessageV2
import dev.chungjungsoo.gptmobile.data.database.entity.PlatformV2
import dev.chungjungsoo.gptmobile.data.model.ChatAttachment
import dev.chungjungsoo.gptmobile.data.model.ClientType
import dev.chungjungsoo.gptmobile.data.model.DeepSeekReasoningEffort
import dev.chungjungsoo.gptmobile.data.repository.DeepSeekModelSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepSeekModelSettingsChatTest {
    private val flash = ModelConstants.DEEPSEEK_DEFAULT_MODEL
    private val pro = ModelConstants.DEEPSEEK_PRO_MODEL
    private val platform = PlatformV2(
        uid = "deepseek",
        name = "DeepSeek",
        compatibleType = ClientType.CUSTOM,
        apiUrl = ModelConstants.DEEPSEEK_API_URL,
        model = flash,
        reasoning = true
    )

    @Test
    fun disabledModelsFallBackForExistingChatsAndReturnWhenReenabled() {
        val originalSettings = DeepSeekModelSettings(flashReasoning = false, proReasoning = true)
        val oldChat = mapOf(platform.uid to pro)
        val anotherOldChat = mapOf(platform.uid to flash)
        val onlyFlash = originalSettings.withEnabled(pro, false)
        val onlyPro = originalSettings.withEnabled(flash, false)

        assertEquals(listOf(flash), onlyFlash.enabledModels)
        assertEquals(flash, resolvePlatformModel(platform, oldChat, onlyFlash).model)
        assertFalse(resolvePlatformModel(platform, oldChat, onlyFlash).reasoning)
        assertEquals(pro, resolvePlatformModel(platform, anotherOldChat, onlyPro).model)
        assertTrue(resolvePlatformModel(platform, anotherOldChat, onlyPro).reasoning)
        assertEquals(pro, resolvePlatformModel(platform, oldChat, originalSettings).model)
        assertEquals(onlyFlash, onlyFlash.withEnabled(flash, false))
        assertEquals(onlyPro, onlyPro.withEnabled(pro, false))
    }

    @Test
    fun disablingAttachmentsStripsProviderContextWithoutChangingStoredMessages() {
        val attachment = ChatAttachment("/image", "/image", "image", "image/jpeg", 20)
        val messages = ChatViewModel.GroupedMessages(
            userMessages = listOf(MessageV2(content = "Describe", platformType = null, attachments = listOf(attachment))),
            assistantMessages = listOf(listOf(MessageV2(content = "Answer", platformType = platform.uid, attachments = listOf(attachment))))
        )
        val disabled = messages.forDeepSeekAttachments(platform, flashAttachmentsEnabled = false)
        assertTrue(disabled.userMessages.single().attachments.isEmpty())
        assertTrue(disabled.assistantMessages.single().single().attachments.isEmpty())
        assertEquals(listOf(attachment), messages.userMessages.single().attachments)
        assertEquals(messages, messages.forDeepSeekAttachments(platform, flashAttachmentsEnabled = true))
        assertTrue(messages.forDeepSeekAttachments(platform.copy(model = pro), true).userMessages.single().attachments.isEmpty())

        val otherProvider = platform.copy(apiUrl = "https://example.com")
        assertEquals(messages, messages.forDeepSeekAttachments(otherProvider, flashAttachmentsEnabled = false))
    }

    @Test
    fun searchAndAttachmentCapabilitiesAreEnforcedPerModel() {
        val enabled = DeepSeekModelSettings(flashWebSearch = true, flashAttachments = true)
        assertTrue(enabled.webSearch(flash))
        assertTrue(enabled.attachments(flash))
        assertFalse(enabled.webSearch(pro))
        assertFalse(enabled.attachments(pro))
        val disabled = enabled.copy(flashWebSearch = false, flashAttachments = false)
        assertFalse(disabled.webSearch(flash))
        assertFalse(disabled.attachments(flash))
    }

    @Test
    fun searchRequestRequiresBothModelPermissionAndTheChatSelection() {
        val allowed = DeepSeekModelSettings(flashWebSearch = true)
        assertTrue(allowed.webSearchForRequest(platform, selectedInChat = true))
        assertFalse(allowed.webSearchForRequest(platform, selectedInChat = false))
        assertFalse(allowed.copy(flashWebSearch = false).webSearchForRequest(platform, selectedInChat = true))
        assertFalse(allowed.webSearchForRequest(platform.copy(model = pro), selectedInChat = true))
        assertFalse(allowed.webSearchForRequest(platform.copy(apiUrl = "https://example.com"), selectedInChat = true))
    }

    @Test
    fun strippingImagesSkipsImageOnlyHistoryWithoutMisaligningTheRemainingAnswers() {
        val image = ChatAttachment("/image", "/image", "image", "image/jpeg", 20)
        val messages = ChatViewModel.GroupedMessages(
            userMessages = listOf(
                MessageV2(content = "", platformType = null, attachments = listOf(image)),
                MessageV2(content = "Earlier question", platformType = null, attachments = listOf(image)),
                MessageV2(content = "New question", platformType = null)
            ),
            assistantMessages = listOf(
                listOf(MessageV2(content = "Image answer", platformType = platform.uid)),
                listOf(MessageV2(content = "Earlier answer", platformType = platform.uid)),
                listOf(MessageV2(content = "", platformType = platform.uid))
            )
        )

        val context = messages.forDeepSeekAttachments(platform, flashAttachmentsEnabled = false)
        assertEquals(listOf("Earlier question", "New question"), context.userMessages.map { it.content })
        assertEquals(listOf("Earlier answer", ""), context.assistantMessages.map { it.single().content })
        assertTrue(context.userMessages.all { it.attachments.isEmpty() })
        assertEquals(listOf(image), messages.userMessages.first().attachments)
    }

    @Test
    fun explicitModelReasoningOffOverridesButDoesNotEraseChatEffort() {
        val savedChatEffort = DeepSeekReasoningEffort.MAX
        val inherited = DeepSeekModelSettings()
        val disabled = inherited.copy(flashReasoning = false)
        val enabledAgain = disabled.copy(flashReasoning = true)
        assertEquals(savedChatEffort, effectiveDeepSeekEffort(platform, savedChatEffort, inherited))
        assertEquals(DeepSeekReasoningEffort.OFF, effectiveDeepSeekEffort(platform, savedChatEffort, disabled))
        assertEquals(savedChatEffort, effectiveDeepSeekEffort(platform, savedChatEffort, enabledAgain))
        assertEquals(savedChatEffort, effectiveDeepSeekEffort(platform.copy(model = pro), savedChatEffort, disabled))
        assertEquals(DeepSeekReasoningEffort.HIGH, effectiveDeepSeekEffort(platform, null, inherited))
        assertEquals(DeepSeekReasoningEffort.OFF, effectiveDeepSeekEffort(platform.copy(reasoning = false), null, inherited))
    }
}
