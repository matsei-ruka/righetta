package dev.ruka.keyline.data.contacts

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

data class ContactHit(
    val id: Long,
    val lookupKey: String,
    val name: String,
    val phone: String?,
)

class ContactsRepository(private val context: Context) {
    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Queries up to [limit] matching contacts by display name or phone number.
     * Never queries ContentResolver if READ_CONTACTS is not already granted.
     */
    fun search(query: String, limit: Int = 3): List<ContactHit> {
        val trimmed = query.trim()
        if (trimmed.length < 2 || !hasPermission()) return emptyList()

        val seen = LinkedHashMap<Long, ContactHit>()
        val filterUri = Uri.withAppendedPath(
            ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI,
            Uri.encode(trimmed),
        )
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        runCatching {
            context.contentResolver.query(
                filterUri,
                projection,
                null,
                null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY + " ASC",
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val lookupCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
                val nameCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext() && seen.size < limit) {
                    if (idCol < 0 || nameCol < 0) break
                    val id = cursor.getLong(idCol)
                    if (id in seen) continue
                    val name = cursor.getString(nameCol)?.trim().orEmpty()
                    if (name.isEmpty()) continue
                    val lookup = if (lookupCol >= 0) cursor.getString(lookupCol).orEmpty() else ""
                    val phone = if (numCol >= 0) cursor.getString(numCol)?.trim()?.takeIf { it.isNotEmpty() } else null
                    seen[id] = ContactHit(id = id, lookupKey = lookup, name = name, phone = phone)
                }
            }
        }
        return seen.values.toList()
    }
}
