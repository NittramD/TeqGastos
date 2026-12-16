package com.example.teqgastos.data.remote.api

import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Contrato Retrofit completo para la API REST corporativa de TeqGastos (TEQMED SpA).
 * Soporta sincronización Outbox idempotente, catálogos maestros, flujo RBAC de rendiciones,
 * carga multipart de comprobantes, telemetría TeqRuta y exportación contable ERP.
 */
interface TeqGastosApiService {

    // --- Sistema ---
    @GET("api/v1/health")
    suspend fun getHealth(): Response<HealthResponse>

    // --- Catálogos ---
    @GET("api/v1/catalogos")
    suspend fun getAllCatalogos(): Response<AllCatalogosResponse>

    @GET("api/v1/catalogos/centros-costo")
    suspend fun getCentrosCosto(): Response<CentrosCostoResponse>

    @GET("api/v1/catalogos/categorias")
    suspend fun getCategoriasGasto(): Response<CategoriasGastoResponse>

    // --- Rendiciones ---
    @GET("api/v1/rendiciones")
    suspend fun getRendiciones(
        @Query("estado") estado: String? = null,
        @Query("tecnicoRut") tecnicoRut: String? = null
    ): Response<RendicionesListResponse>

    @GET("api/v1/rendiciones/{id}")
    suspend fun getRendicionById(
        @Path("id") id: Long
    ): Response<RendicionSingleResponse>

    @GET("api/v1/rendiciones/key/{idempotencyKey}")
    suspend fun getRendicionByKey(
        @Path("idempotencyKey") idempotencyKey: String
    ): Response<RendicionSingleResponse>

    @POST("api/v1/rendiciones")
    suspend fun createRendicion(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: SyncRendicionRequest
    ): Response<RendicionSingleResponse>

    @PUT("api/v1/rendiciones/sync")
    suspend fun syncRendicionOutbox(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: SyncRendicionRequest
    ): Response<RendicionSingleResponse>

    @PATCH("api/v1/rendiciones/{id}/estado")
    suspend fun updateEstadoRendicion(
        @Path("id") id: Long,
        @Body request: UpdateEstadoRendicionRequest
    ): Response<RendicionSingleResponse>

    @GET("api/v1/rendiciones/{id}/auditoria")
    suspend fun getAuditoriaByRendicion(
        @Path("id") id: Long
    ): Response<AuditoriaListResponse>

    @DELETE("api/v1/rendiciones/{id}")
    suspend fun deleteRendicion(
        @Path("id") id: Long
    ): Response<ResponseBody>

    // --- Gastos y Comprobantes ---
    @GET("api/v1/gastos")
    suspend fun getAllGastos(): Response<GastosListResponse>

    @GET("api/v1/gastos/rendicion/{rendicionId}")
    suspend fun getGastosByRendicion(
        @Path("rendicionId") rendicionId: Long
    ): Response<GastosListResponse>

    @POST("api/v1/gastos")
    suspend fun createGasto(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: SyncGastoRequest
    ): Response<GastoSingleResponse>

    @PUT("api/v1/gastos/sync")
    suspend fun syncGastoOutbox(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: SyncGastoRequest
    ): Response<GastoSingleResponse>

    @PATCH("api/v1/gastos/{id}/estado")
    suspend fun updateEstadoGasto(
        @Path("id") id: Long,
        @Body request: UpdateEstadoGastoRequest
    ): Response<GastoSingleResponse>

    @DELETE("api/v1/gastos/key/{idempotencyKey}")
    suspend fun deleteGastoByKey(
        @Path("idempotencyKey") idempotencyKey: String
    ): Response<DeleteGastoResponse>

    @Multipart
    @POST("api/v1/gastos/upload")
    suspend fun uploadComprobante(
        @Part foto: MultipartBody.Part
    ): Response<UploadComprobanteResponse>

    // --- TeqRuta GPS ---
    @GET("api/v1/teqruta/tramos")
    suspend fun getTramosTeqRuta(): Response<TramosTeqRutaResponse>

    @GET("api/v1/teqruta/conductores")
    suspend fun getConductoresFlota(): Response<ConductoresFlotaResponse>

    @PATCH("api/v1/teqruta/conductores/{id}/ubicacion")
    suspend fun updateUbicacionConductor(
        @Path("id") conductorId: String,
        @Body request: UpdateUbicacionConductorRequest
    ): Response<ResponseBody>

    // --- Finanzas y ERP ---
    @GET("api/v1/finanzas/resumen")
    suspend fun getFinanzasResumen(): Response<FinanzasResumenResponse>

    @GET("api/v1/finanzas/export")
    suspend fun exportErpCsv(
        @Query("formato") formato: String = "csv",
        @Query("estado") estado: String? = null
    ): Response<ResponseBody>
}
