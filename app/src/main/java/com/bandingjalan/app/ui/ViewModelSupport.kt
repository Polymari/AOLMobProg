package com.bandingjalan.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import retrofit2.HttpException
import java.io.IOException
import kotlinx.coroutines.CancellationException

/** Tiny manual factory so screens can build ViewModels from the AppContainer. */
class SimpleViewModelFactory<T : ViewModel>(private val creator: () -> T) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <M : ViewModel> create(modelClass: Class<M>): M = creator() as M
}

/**
 * One user-facing message per failure kind (PRD §4.5 error matrix):
 * offline/IO, HTTP, and validation errors stay distinct and retryable.
 */
fun Throwable.toUserMessage(): String = when (this) {
    is CancellationException -> throw this
    is HttpException -> "Server bermasalah (HTTP ${code()}). Data tersimpan tetap aman — coba lagi."
    is IOException -> "Tidak ada koneksi internet. Data tersimpan tetap aman — coba lagi."
    is IllegalArgumentException -> message ?: "Masukan belum valid."
    else -> message?.let { "Terjadi kesalahan: $it" } ?: "Terjadi kesalahan tak terduga. Coba lagi."
}
