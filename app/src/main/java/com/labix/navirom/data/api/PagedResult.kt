package com.labix.navirom.data.api

data class PagedResult<T>(val items: List<T>, val hasMore: Boolean)

enum class ServerAlbumSort { NAME, ARTIST }
