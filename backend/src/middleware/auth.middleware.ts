import { Request, Response, NextFunction, RequestHandler } from 'express';
import type { RowDataPacket } from 'mysql2/promise';
import { normalizeRut, pool } from '../db/database';
import jwt from 'jsonwebtoken';
import { config } from '../config/env';

export interface AuthUserPayload {
  id: number;
  rut: string;
  nombre: string;
  rol: 'TECNICO' | 'SUPERVISOR' | 'FINANZAS';
  email: string;
}

declare global {
  namespace Express {
    interface Request {
      user?: AuthUserPayload;
    }
  }
}

export const authenticateToken = (req: Request, res: Response, next: NextFunction): void => {
  const authHeader = req.headers['authorization'];
  const token = authHeader && authHeader.startsWith('Bearer ') ? authHeader.split(' ')[1] : null;

  if (!token) {
    res.status(401).json({
      success: false,
      error: 'Token de acceso no proporcionado'
    });
    return;
  }

  try {
    const decoded = jwt.verify(token, config.jwtSecret) as AuthUserPayload;
    req.user = decoded;
    next();
  } catch (err) {
    res.status(401).json({
      success: false,
      error: 'Token inválido o expirado'
    });
    return;
  }
};

export const requireRole = (...roles: ('TECNICO' | 'SUPERVISOR' | 'FINANZAS')[]) => {
  return (req: Request, res: Response, next: NextFunction): void => {
    if (!req.user) {
      res.status(401).json({
        success: false,
        error: 'Usuario no autenticado'
      });
      return;
    }

    if (!roles.includes(req.user.rol)) {
      res.status(403).json({
        success: false,
        error: `Acceso denegado: se requiere rol [${roles.join(', ')}]`
      });
      return;
    }

    next();
  };
};

/** Aplica al detalle y a la cola el mismo alcance por técnico que usan las listas. */
export function verificarPropietario(recurso: 'rendicion' | 'gasto'): RequestHandler {
  return async (req, res, next) => {
    if (req.user?.rol !== 'TECNICO') return next();
    try {
      const clave = req.params.idempotencyKey ?? req.body?.idempotencyKey;
      const condiciones: string[] = [];
      const valores: (string | number)[] = [];
      const identificador = req.params.id ?? req.params.rendicionId;
      const alias = recurso === 'gasto' ? 'g' : 'r';
      if (identificador !== undefined) {
        if (!/^[1-9]\d*$/.test(identificador)) {
          res.status(400).json({ success: false, error: 'Identificador no válido' });
          return;
        }
        condiciones.push(`${alias}.id = ?`);
        valores.push(identificador);
      } else if (clave) {
        condiciones.push(`${alias}.idempotency_key = ?`);
        valores.push(clave);
      }
      if (recurso === 'gasto' && !identificador && (req.body?.rendicionIdempotencyKey || req.body?.rendicionId)) {
        const uuid = req.body.rendicionIdempotencyKey;
        condiciones.push(uuid ? 'r.idempotency_key = ?' : 'r.id = ?');
        valores.push(uuid || req.body.rendicionId);
      }
      if (condiciones.length) {
        const join = recurso === 'gasto' ? 'LEFT JOIN gastos g ON g.rendicion_id = r.id' : '';
        const [rows] = await pool.query<RowDataPacket[]>(
          `SELECT DISTINCT r.tecnico_rut FROM rendiciones r ${join} WHERE ${condiciones.join(' OR ')}`, valores
        );
        if (rows.some(row => normalizeRut(row.tecnico_rut) !== normalizeRut(req.user!.rut))) {
          res.status(403).json({ success: false, error: 'La rendición pertenece a otro técnico' });
          return;
        }
      }
      next();
    } catch (err) {
      next(err);
    }
  };
}
