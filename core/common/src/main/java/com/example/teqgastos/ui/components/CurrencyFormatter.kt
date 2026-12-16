package com.example.teqgastos.ui.components

import java.text.NumberFormat
import java.util.Locale

// NumberFormat es mutable. Cada hilo reutiliza su propia instancia.
private val pesosChilenos = object : ThreadLocal<NumberFormat>() {
    override fun initialValue(): NumberFormat = NumberFormat.getCurrencyInstance(Locale("es", "CL")).apply {
        maximumFractionDigits = 0
    }
}

fun Double.formatClp(): String = pesosChilenos.get()!!.format(this)
