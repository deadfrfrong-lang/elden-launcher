package dev.elden.launcher.ps4

import android.os.ParcelFileDescriptor
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/** Random-access reader for seekable documents selected through Android's Storage Access Framework. */
class ContentUriPkgSource(parcelFileDescriptor: ParcelFileDescriptor) : PkgParser.PkgSource {
    private val input = ParcelFileDescriptor.AutoCloseInputStream(parcelFileDescriptor)
    private val channel: FileChannel = input.channel

    override fun readAt(offset: Long, buffer: ByteArray, bufferOffset: Int, len: Int): Int =
        channel.read(ByteBuffer.wrap(buffer, bufferOffset, len), offset)

    override fun size(): Long = channel.size()

    override fun close() = input.close()
}
