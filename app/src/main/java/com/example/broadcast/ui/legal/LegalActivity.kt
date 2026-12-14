package com.example.broadcast.ui.legal

import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.example.broadcast.databinding.ActivityLegalBinding
import com.example.broadcast.ui.common.ThemedActivity

/** 이용약관/개인정보처리방침을 같은 화면으로 재사용한다 — 제목/본문만 다르게 넘긴다. */
class LegalActivity : ThemedActivity() {

    private lateinit var binding: ActivityLegalBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLegalBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.backButton.setOnClickListener { finish() }
        binding.legalTitle.text = intent.getStringExtra(EXTRA_TITLE)
        binding.legalBody.text = intent.getStringExtra(EXTRA_BODY)
    }

    companion object {
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_BODY = "body"

        fun newIntent(context: Context, title: String, body: String): Intent =
            Intent(context, LegalActivity::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_BODY, body)
            }
    }
}
