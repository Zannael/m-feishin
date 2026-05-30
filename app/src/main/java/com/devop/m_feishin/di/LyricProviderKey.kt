package com.devop.m_feishin.di

import com.devop.m_feishin.data.lyrics.LyricSource
import dagger.MapKey

@MapKey
annotation class LyricProviderKey(val value: LyricSource)
