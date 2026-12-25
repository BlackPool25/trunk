package dev.shreyas.storageauditor.model

enum class Category { IMAGE, VIDEO, AUDIO, DOCUMENT, APK, ARCHIVE, OTHER }

enum class Source {
    OTHER,
    WHATSAPP_IMAGE,
    WHATSAPP_VIDEO,
    WHATSAPP_VOICE,
    WHATSAPP_AUDIO,
    WHATSAPP_DOC,
    WHATSAPP_STICKER,
    WHATSAPP_STATUS,
    WHATSAPP_GIF,
    WHATSAPP_OTHER,
    WHATSAPP_BACKUP,
}

enum class SubSource { NONE, SENT, STATUSES, THUMBNAILS, BACKUP }

enum class ProtectedKind { NONE, WHATSAPP_BACKUP, USER_PROTECTED, SYSTEM_RESERVED }

enum class EntryKind { FILE, DIR, OTHER }

enum class TrashKind { FILE, FOLDER }

enum class TrashOrigin { USER, JOB, REPLACE, ARCHIVE, AUTO }

enum class JobType { DELETE, COMPRESS_IMAGES, COMPRESS_WAV_FLAC, TRANSCODE_VIDEOS, ARCHIVE, EXTRACT_ARCHIVE, PURGE_TRASH, PURGE_VERIFIED }

enum class JobState { PLANNED, RUNNING, PAUSED, DONE, FAILED, CANCELLED }

enum class JobItemKind { FILE, FOLDER }

enum class JobItemState { PENDING, DONE, FAILED, SKIPPED }

enum class PeriodGranularity { YEAR, QUARTER, MONTH, CUSTOM }

enum class ReclaimKind { TRASH_PURGE, VERIFIED_ORIGINALS_PURGE }
