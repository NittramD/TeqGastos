package com.example.teqgastos.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

internal fun String.rutEditable() = filterNot { it == '.' || it == '-' || it.isWhitespace() }

// Los separadores son visuales. El cursor y el borrado operan sobre el RUT sin formato.
internal object RutVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (text.any { it !in '0'..'9' && it != 'K' && it != 'k' }) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        val formatted = RutValidator.formatRut(text.text)
        val originales = IntArray(text.length + 1)
        val visibles = IntArray(formatted.length + 1)
        var original = 0
        formatted.forEachIndexed { index, c ->
            if (c != '.' && c != '-') originales[++original] = index + 1
            visibles[index + 1] = original
        }
        return TransformedText(AnnotatedString(formatted), object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = originales[offset]
            override fun transformedToOriginal(offset: Int) = visibles[offset]
        })
    }
}
