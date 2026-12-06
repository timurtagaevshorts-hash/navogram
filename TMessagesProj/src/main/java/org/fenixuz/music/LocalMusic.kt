package org.fenixuz.music

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.database.Cursor
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.FileLoader
import org.telegram.messenger.FileLog
import org.telegram.messenger.MediaController
import org.telegram.messenger.MessageObject
import org.telegram.messenger.UserConfig
import org.telegram.messenger.Utilities
import org.telegram.messenger.audioinfo.AudioInfo
import org.telegram.tgnet.TLRPC
import java.io.File

/** Local tracks of the phone, turned into playable MessageObjects for MediaController. */
object LocalMusic {

    const val REQUEST_CODE = 481

    @JvmField
    val songs = ArrayList<MediaController.AudioEntry>()

    var loaded = false
        private set

    private var scanning = false

    private fun permissionName() =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE

    @JvmStatic
    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(ApplicationLoader.applicationContext, permissionName()) ==
            PackageManager.PERMISSION_GRANTED

    @JvmStatic
    fun requestPermission(activity: Activity?) {
        activity?.requestPermissions(arrayOf(permissionName()), REQUEST_CODE)
    }

    @JvmStatic
    fun isLoaded() = loaded

    @JvmStatic
    fun isScanning() = scanning

    /** Must be called on the UI thread. [done] runs on the UI thread when the list is ready. */
    @JvmStatic
    @JvmOverloads
    fun scan(account: Int, done: Utilities.Callback<Void>? = null) {
        if (scanning) {
            return
        }
        if (!hasPermission()) {
            done?.run(null)
            return
        }
        scanning = true
        Utilities.globalQueue.postRunnable {
            val found = ArrayList<MediaController.AudioEntry>()
            var cursor: Cursor? = null
            try {
                val projection = arrayOf(
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.ARTIST,
                    MediaStore.Audio.Media.TITLE,
                    MediaStore.Audio.Media.DATA,
                    MediaStore.Audio.Media.DURATION,
                    MediaStore.Audio.Media.ALBUM
                )
                cursor = ApplicationLoader.applicationContext.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    MediaStore.Audio.Media.IS_MUSIC + " != 0",
                    null,
                    MediaStore.Audio.Media.TITLE
                )
                var id = -2000000000
                while (cursor != null && cursor.moveToNext()) {
                    val entry = MediaController.AudioEntry()
                    entry.id = cursor.getInt(0).toLong()
                    entry.author = cursor.getString(1)
                    entry.title = cursor.getString(2)
                    entry.path = cursor.getString(3)
                    entry.duration = (cursor.getLong(4) / 1000).toInt()
                    entry.genre = cursor.getString(5)
                    val file = File(entry.path)
                    if (file.exists()) {
                        entry.messageObject = buildMessage(account, id, entry, file)
                        if (entry.messageObject != null) {
                            found.add(entry)
                        }
                    }
                    id--
                }
            } catch (e: Exception) {
                FileLog.e(e)
            } finally {
                try {
                    cursor?.close()
                } catch (e: Exception) {
                }
            }
            AndroidUtilities.runOnUIThread {
                songs.clear()
                songs.addAll(found)
                loaded = true
                scanning = false
                done?.run(null)
            }
        }
    }

    private fun buildMessage(
        account: Int,
        id: Int,
        entry: MediaController.AudioEntry,
        file: File
    ): MessageObject? {
        return try {
            val message = TLRPC.TL_message()
            message.out = true
            message.id = id
            message.peer_id = TLRPC.TL_peerUser()
            message.from_id = TLRPC.TL_peerUser()
            val myId = UserConfig.getInstance(account).clientUserId
            message.peer_id.user_id = myId
            message.from_id.user_id = myId
            message.date = (System.currentTimeMillis() / 1000).toInt()
            message.message = ""
            message.attachPath = entry.path
            message.media = TLRPC.TL_messageMediaDocument()
            message.media.flags = message.media.flags or 3
            message.media.document = TLRPC.TL_document()
            message.flags = message.flags or TLRPC.MESSAGE_FLAG_HAS_MEDIA or TLRPC.MESSAGE_FLAG_HAS_FROM_ID

            val ext = FileLoader.getFileExtension(file)
            val document = message.media.document
            document.id = 0
            document.access_hash = 0
            document.file_reference = ByteArray(0)
            document.date = message.date
            document.mime_type = "audio/" + (if (ext.isNotEmpty()) ext else "mp3")
            document.size = file.length()
            document.dc_id = 0

            val attributeAudio = TLRPC.TL_documentAttributeAudio()
            attributeAudio.duration = entry.duration.toDouble()
            attributeAudio.title = entry.title
            attributeAudio.performer = entry.author
            attributeAudio.flags = attributeAudio.flags or 3
            document.attributes.add(attributeAudio)

            val fileName = TLRPC.TL_documentAttributeFilename()
            fileName.file_name = file.name
            document.attributes.add(fileName)

            val messageObject = MessageObject(account, message, false, true)
            val cover = try {
                AudioInfo.getAudioInfo(file)?.cover
            } catch (e: Exception) {
                null
            }
            if (cover != null && !cover.isRecycled) {
                val size = AndroidUtilities.dp(44f)
                messageObject.audioCover =
                    if (cover.width > size || cover.height > size) {
                        val scale = minOf(size.toFloat() / cover.width, size.toFloat() / cover.height)
                        Bitmap.createScaledBitmap(
                            cover,
                            (cover.width * scale).toInt(),
                            (cover.height * scale).toInt(),
                            true
                        )
                    } else {
                        cover
                    }
            }
            messageObject
        } catch (e: Exception) {
            FileLog.e(e)
            null
        }
    }
}
