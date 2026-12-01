package com.example.teqgastos.model

/**
 * Representa una cuenta de demostración oficial para cada rol corporativo de TEQMED SpA.
 * Única fuente de verdad compartida entre Android (Login, AccountSwitcher, Seed Room) y el Backend Node.js.
 */
data class DemoAccount(
    val role: UserRole,
    val nombre: String,
    val rut: String,
    val claveDemo: String,
    val email: String,
    val cargo: String,
    val sedeBase: String,
    val vehiculoAsignado: String? = null,
    val patenteVehiculo: String? = null,
    val resumenPermisos: String
)

object DemoAccountsCatalog {
    const val DEFAULT_DEMO_PASSWORD = "teqmed2026"

    val TECNICO_ACCOUNT = DemoAccount(
        role = UserRole.TECNICO,
        nombre = "Gerardo Galán",
        rut = "17.482.913-K",
        claveDemo = DEFAULT_DEMO_PASSWORD,
        email = "gerardo.galan@teqmed.cl",
        cargo = "Ingeniero Biomédico de Terreno · Conductor",
        sedeBase = "Base TEQMED Concepción",
        vehiculoAsignado = "Toyota Hilux 4x4",
        patenteVehiculo = "KZ-RT-42",
        resumenPermisos = "Crea rendiciones, registra gastos OCR/GPS, sincroniza offline y comparte ruta en vivo."
    )

    val SUPERVISOR_ACCOUNT = DemoAccount(
        role = UserRole.SUPERVISOR,
        nombre = "Dra. Marcela Fuentes",
        rut = "12.839.210-4",
        claveDemo = DEFAULT_DEMO_PASSWORD,
        email = "marcela.fuentes@teqmed.cl",
        cargo = "Jefatura de Servicio Técnico Macrozona Sur",
        sedeBase = "Casa Matriz TEQMED Concepción",
        resumenPermisos = "Revisa rendiciones, firma aprobaciones digitales, observa gastos y monitorea conductores en ruta."
    )

    val FINANZAS_ACCOUNT = DemoAccount(
        role = UserRole.FINANZAS,
        nombre = "Roberto Cabrera",
        rut = "14.209.811-3",
        claveDemo = DEFAULT_DEMO_PASSWORD,
        email = "roberto.cabrera@teqmed.cl",
        cargo = "Analista Senior de Finanzas y ERP",
        sedeBase = "Administración Central TEQMED",
        resumenPermisos = "Auditoría tributaria IVA 19%, emisión de reembolsos y exportación contable a ERP/Nómina."
    )

    val ALL_ACCOUNTS: List<DemoAccount> = listOf(
        TECNICO_ACCOUNT,
        SUPERVISOR_ACCOUNT,
        FINANZAS_ACCOUNT
    )

    fun forRole(role: UserRole): DemoAccount = when (role) {
        UserRole.TECNICO -> TECNICO_ACCOUNT
        UserRole.SUPERVISOR -> SUPERVISOR_ACCOUNT
        UserRole.FINANZAS -> FINANZAS_ACCOUNT
    }

    fun findByRut(rut: String): DemoAccount? {
        val clean = rut.replace(".", "").replace("-", "").uppercase()
        return ALL_ACCOUNTS.firstOrNull {
            it.rut.replace(".", "").replace("-", "").uppercase() == clean
        }
    }
}
