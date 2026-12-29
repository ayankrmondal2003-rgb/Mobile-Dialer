package com.ayan.dialer.recorder

import androidx.core.content.FileProvider

/**
 * Hands one recording to the app the owner picks in the share sheet, read-only and only for that
 * share. It serves nothing but `filesDir/recordings` (`res/xml/recorder_file_paths.xml`, named in
 * the manifest's meta-data, which `getUriForFile` reads), is not exported, and other apps can't
 * list the folder. Its own class, so it never clashes with another FileProvider in the merged
 * manifest.
 */
class RecordingFileProvider : FileProvider()
