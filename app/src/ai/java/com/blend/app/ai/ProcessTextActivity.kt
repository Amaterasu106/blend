package com.blend.app.ai

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import com.blend.app.MainActivity
import com.blend.app.service.BlendOverlayService

/**
 * Translucent Activity invoked by Android's text selection menu (ACTION_PROCESS_TEXT)
 * or Share sheet (ACTION_SEND text/plain) in the 'ai' flavor.
 * Forwards selected text straight into the floating BLEND AI bubble (or in-app bubble fallback).
 */
class ProcessTextActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val shared = when (intent?.action) {
            Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            else -> null
        }?.trim().orEmpty()

        if (shared.isNotEmpty()) {
            if (Settings.canDrawOverlays(this)) {
                BlendOverlayService.openAiWithText(this, shared)
            } else {
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        .putExtra(MainActivity.EXTRA_SHARED_TEXT, shared)
                )
            }
        }

        finish()
    }
}
