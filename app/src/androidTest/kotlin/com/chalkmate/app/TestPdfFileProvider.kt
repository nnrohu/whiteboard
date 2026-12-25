package com.chalkmate.app

import androidx.core.content.FileProvider

/** Test-only external authority provider so instrumented tests hit production self-authority checks. */
class TestPdfFileProvider : FileProvider()
