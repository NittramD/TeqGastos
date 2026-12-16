import { RequestHandler } from 'express';
import { ESTADOS_GASTO_VALIDOS, ESTADOS_RENDICION_VALIDOS } from '../db/database';

function esFecha(valor: unknown): valor is string {
  if (typeof valor !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(valor)) return false;
  const fecha = new Date(valor);
  return Number.isFinite(fecha.getTime()) && fecha.toISOString().slice(0, 10) === valor;
}

function numero(valor: unknown) {
  if (typeof valor === 'number') return valor;
  return typeof valor === 'string' && valor.trim() ? Number(valor) : NaN;
}

// POST, PUT y la cola de Android deben aplicar las mismas reglas de entrada.
export function validarEscritura(tipo: 'rendicion' | 'gasto'): RequestHandler {
  return (req, res, next) => {
    const datos = req.body;
    const invalidar = (error: string) => { res.status(400).json({ success: false, error }); };
    if (!datos || typeof datos !== 'object' || Array.isArray(datos)) return invalidar('Se esperaba un objeto JSON');
    const clave = req.header('Idempotency-Key')?.trim();
    if (datos.idempotencyKey !== undefined || clave !== undefined) {
      const id = datos.idempotencyKey ?? clave;
      if (typeof id !== 'string' || !id.trim() || id.trim().length > 128 || (clave && clave !== id.trim())) {
        return invalidar('La clave de sincronización debe ser válida y coincidir con la cabecera');
      }
      datos.idempotencyKey = id.trim();
    }
    const estados: string[] = tipo === 'gasto' ? ESTADOS_GASTO_VALIDOS : ESTADOS_RENDICION_VALIDOS;
    if (datos.estado !== undefined && !estados.includes(String(datos.estado).trim().toUpperCase())) {
      return invalidar('Estado no válido');
    }
    if (tipo === 'gasto') {
      for (const campo of ['montoClp', 'montoOriginal', 'tasaConversion']) {
        if (datos[campo] === undefined) continue;
        const valor = numero(datos[campo]);
        if (!Number.isFinite(valor) || valor <= 0) return invalidar(`${campo} debe ser mayor que cero`);
      }
      if (datos.fechaGasto !== undefined && !esFecha(datos.fechaGasto)) return invalidar('Fecha del gasto no válida');
    } else {
      if (datos.titulo !== undefined && (typeof datos.titulo !== 'string' || !datos.titulo.trim())) {
        return invalidar('El título no puede quedar vacío');
      }
      if (datos.fondoInicial !== undefined && !(Number.isFinite(numero(datos.fondoInicial)) && numero(datos.fondoInicial) >= 0)) {
        return invalidar('El anticipo debe ser un número mayor o igual a cero');
      }
      if ((datos.fechaInicio !== undefined && !esFecha(datos.fechaInicio)) ||
          (datos.fechaFin !== undefined && !esFecha(datos.fechaFin)) ||
          datos.fechaInicio > datos.fechaFin) return invalidar('Período de rendición no válido');
    }
    next();
  };
}
