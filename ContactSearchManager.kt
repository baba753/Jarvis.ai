package com.jarvis.ai.core

import android.content.Context
import android.provider.ContactsContract
import com.jarvis.ai.model.ContactEntry
import com.jarvis.ai.model.MatchCandidate
import com.jarvis.ai.model.PhoneNumberEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads the REAL Android Contacts Provider after READ_CONTACTS permission is granted.
 * Supports display names, multiple phone numbers per contact, nicknames, duplicate names,
 * and Roman Urdu / Urdu / English matching. Never uses hardcoded sample contacts.
 */
class ContactSearchManager(private val context: Context) {

    suspend fun loadAllContacts(): List<ContactEntry> = withContext(Dispatchers.IO) {
        val nicknameByContactId = loadNicknames()
        val contactsMap = linkedMapOf<String, MutableContactBuilder>()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE,
            ContactsContract.CommonDataKinds.Phone.LABEL,
            ContactsContract.CommonDataKinds.Phone.IS_PRIMARY
        )

        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} ASC"
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
            val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val typeIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.TYPE)
            val labelIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.LABEL)
            val primaryIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.IS_PRIMARY)

            while (cursor.moveToNext()) {
                val id = cursor.getString(idIdx) ?: continue
                val displayName = cursor.getString(nameIdx)?.trim().orEmpty()
                val rawNumber = cursor.getString(numIdx)?.trim().orEmpty()
                if (displayName.isEmpty() || rawNumber.isEmpty()) continue

                val normalizedNumber = rawNumber.replace(Regex("[^+0-9]"), "")
                val typeInt = cursor.getInt(typeIdx)
                val customLabel = cursor.getString(labelIdx)
                val typeLabel = ContactsContract.CommonDataKinds.Phone.getTypeLabel(
                    context.resources, typeInt, customLabel
                ).toString()
                val isPrimary = cursor.getInt(primaryIdx) != 0

                val builder = contactsMap.getOrPut(id) {
                    MutableContactBuilder(id, displayName, nicknameByContactId[id])
                }
                if (builder.numbers.none { it.normalizedNumber == normalizedNumber }) {
                    builder.numbers.add(
                        PhoneNumberEntry(
                            number = rawNumber,
                            normalizedNumber = normalizedNumber,
                            typeLabel = typeLabel.ifBlank { "Mobile" },
                            isPrimary = isPrimary
                        )
                    )
                }
            }
        }

        contactsMap.values.map { it.build() }
    }

    suspend fun searchContacts(query: String, limit: Int = 6): List<MatchCandidate<ContactEntry>> {
        val normQuery = TextNormalizer.normalize(query)
        if (normQuery.isEmpty()) return emptyList()

        val allContacts = loadAllContacts()
        return allContacts.mapNotNull { contact ->
            val nameScore = TextNormalizer.similarity(normQuery, contact.displayName)
            val nickScore = contact.nickname?.let { TextNormalizer.similarity(normQuery, it) } ?: 0.0
            val tokenScore = contact.displayName
                .split(Regex("\\s+"))
                .maxOfOrNull { TextNormalizer.similarity(normQuery, it) * 0.96 } ?: 0.0

            val best = maxOf(nameScore, nickScore, tokenScore)
            if (best >= 0.62) MatchCandidate(contact, best) else null
        }
            .sortedByDescending { it.score }
            .take(limit)
    }

    private fun loadNicknames(): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val projection = arrayOf(
            ContactsContract.Data.CONTACT_ID,
            ContactsContract.CommonDataKinds.Nickname.NAME
        )
        val selection = "${ContactsContract.Data.MIMETYPE} = ?"
        val args = arrayOf(ContactsContract.CommonDataKinds.Nickname.CONTENT_ITEM_TYPE)

        context.contentResolver.query(
            ContactsContract.Data.CONTENT_URI,
            projection,
            selection,
            args,
            null
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data.CONTACT_ID)
            val nickIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Nickname.NAME)
            while (cursor.moveToNext()) {
                val id = cursor.getString(idIdx) ?: continue
                val nick = cursor.getString(nickIdx)?.trim().orEmpty()
                if (nick.isNotEmpty()) map[id] = nick
            }
        }
        return map
    }

    private class MutableContactBuilder(
        val id: String,
        val displayName: String,
        val nickname: String?,
        val numbers: MutableList<PhoneNumberEntry> = mutableListOf()
    ) {
        fun build(): ContactEntry = ContactEntry(id, displayName, nickname, numbers.toList())
    }
}
