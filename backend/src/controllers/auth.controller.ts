import { Request, Response } from 'express';
import { randomUUID } from 'crypto';
import bcrypt from 'bcryptjs';
import jwt from 'jsonwebtoken';
import { PoolConnection, ResultSetHeader, RowDataPacket } from 'mysql2/promise';
import {
  pool,
  mapUsuarioRow,
  normalizeRut,
  UserRole,
  Usuario
} from '../db/database';
import { config } from '../config/env';
import { AuthUserPayload } from '../middleware/auth.middleware';

const VALID_ROLES: UserRole[] = ['TECNICO', 'SUPERVISOR', 'FINANZAS'];

function formatChileanRut(raw: string): string {
  const clean = normalizeRut(raw);
  if (clean.length < 2) return raw.trim();
  const body = clean.slice(0, -1);
  const dv = clean.slice(-1);
  const formattedBody = body.replace(/\B(?=(\d{3})+(?!\d))/g, '.');
  return `${formattedBody}-${dv}`;
}

function isValidChileanRut(raw: string): boolean {
  const clean = normalizeRut(raw);
  if (!/^\d{7,8}[0-9K]$/.test(clean)) return false;
  const body = clean.slice(0, -1);
  const dv = clean.slice(-1);

  let sum = 0;
  let multiplier = 2;
  for (let i = body.length - 1; i >= 0; i--) {
    sum += parseInt(body[i], 10) * multiplier;
    multiplier = multiplier === 7 ? 2 : multiplier + 1;
  }
  const mod = 11 - (sum % 11);
  const expectedDv = mod === 11 ? '0' : mod === 10 ? 'K' : String(mod);
  return dv === expectedDv;
}

async function issueTokensForUser(usuario: Usuario, db: PoolConnection | typeof pool = pool) {
  const payload: AuthUserPayload = {
    id: usuario.id,
    rut: usuario.rut,
    nombre: usuario.nombre,
    rol: usuario.rol,
    email: usuario.email
  };

  const accessToken = jwt.sign(payload, config.jwtSecret, {
    expiresIn: config.jwtExpiresIn as jwt.SignOptions['expiresIn'],
    jwtid: randomUUID()
  });

  const refreshTokenValue = jwt.sign({ rut: usuario.rut }, config.jwtRefreshSecret, {
    expiresIn: config.jwtRefreshExpiresIn as jwt.SignOptions['expiresIn'],
    jwtid: randomUUID()
  });

  const access = jwt.decode(accessToken) as jwt.JwtPayload;
  const refresh = jwt.decode(refreshTokenValue) as jwt.JwtPayload;
  await db.query('DELETE FROM refresh_tokens WHERE expires_at <= ?', [Date.now()]);
  await db.query(
    'INSERT INTO refresh_tokens (token, rut, expires_at) VALUES (?, ?, ?)',
    [refreshTokenValue, usuario.rut, refresh.exp! * 1000]
  );

  return {
    accessToken,
    refreshToken: refreshTokenValue,
    expiresIn: access.exp! - access.iat!,
    tokenType: 'Bearer',
    usuario: {
      rut: usuario.rut,
      nombre: usuario.nombre,
      rol: usuario.rol,
      email: usuario.email
    }
  };
}

export const register = async (req: Request, res: Response): Promise<void> => {
  try {
    const { rut, nombre, email, clave, rol } = req.body || {};

    if (!rut || !nombre || !clave) {
      res.status(400).json({
        success: false,
        error: 'RUT, nombre completo y contraseña son obligatorios'
      });
      return;
    }

    if (!isValidChileanRut(rut)) {
      res.status(400).json({
        success: false,
        error: 'RUT inválido (falló verificación de Módulo 11)'
      });
      return;
    }

    if (String(clave).trim().length < 4) {
      res.status(400).json({
        success: false,
        error: 'La contraseña debe tener al menos 4 caracteres'
      });
      return;
    }

    const upperRole = String(rol || 'TECNICO').trim().toUpperCase() as UserRole;
    const resolvedRole: UserRole = VALID_ROLES.includes(upperRole) ? upperRole : 'TECNICO';

    const cleanInputRut = normalizeRut(rut);
    const formattedRut = formatChileanRut(rut);
    const cleanEmail = email
      ? String(email).trim().toLowerCase()
      : `${cleanInputRut.toLowerCase()}@teqmed.cl`;

    const [existingUsers] = await pool.query<RowDataPacket[]>('SELECT rut, email FROM usuarios');
    const rutDuplicado = existingUsers.find((u) => normalizeRut(String(u.rut)) === cleanInputRut);
    if (rutDuplicado) {
      res.status(409).json({
        success: false,
        error: `Ya existe un usuario registrado con el RUT ${formattedRut}`
      });
      return;
    }

    if (email) {
      const emailDuplicado = existingUsers.find((u) => String(u.email).toLowerCase() === cleanEmail);
      if (emailDuplicado) {
        res.status(409).json({
          success: false,
          error: `Ya existe un usuario registrado con el correo ${cleanEmail}`
        });
        return;
      }
    }

    const salt = bcrypt.genSaltSync(10);
    const hashedPassword = bcrypt.hashSync(String(clave).trim(), salt);

    const [insertResult] = await pool.query<ResultSetHeader>(
      'INSERT INTO usuarios (rut, nombre, clave, rol, email) VALUES (?, ?, ?, ?, ?)',
      [formattedRut, String(nombre).trim(), hashedPassword, resolvedRole, cleanEmail]
    );

    const nuevoUsuario: Usuario = {
      id: insertResult.insertId,
      rut: formattedRut,
      nombre: String(nombre).trim(),
      clave: hashedPassword,
      rol: resolvedRole,
      email: cleanEmail
    };

    const authPayload = await issueTokensForUser(nuevoUsuario);
    res.status(201).json(authPayload);
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const login = async (req: Request, res: Response): Promise<void> => {
  try {
    const { rut, clave } = req.body || {};

    if (!rut || !clave) {
      res.status(400).json({
        success: false,
        error: 'RUT y clave son obligatorios'
      });
      return;
    }

    const normalizedInputRut = normalizeRut(rut);
    const [rows] = await pool.query<RowDataPacket[]>('SELECT * FROM usuarios');
    const usuarioRow = rows.find((u) => normalizeRut(String(u.rut)) === normalizedInputRut);

    if (!usuarioRow) {
      res.status(401).json({
        success: false,
        error: 'No existe un usuario registrado con este RUT'
      });
      return;
    }

    const usuario = mapUsuarioRow(usuarioRow);
    const isMatch = bcrypt.compareSync(String(clave), usuario.clave);
    if (!isMatch) {
      res.status(401).json({
        success: false,
        error: 'Contraseña incorrecta para el RUT ingresado'
      });
      return;
    }

    res.json(await issueTokensForUser(usuario));
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const refreshToken = async (req: Request, res: Response): Promise<void> => {
  try {
    const { refreshToken: incomingToken } = req.body || {};

    if (!incomingToken) {
      res.status(400).json({
        success: false,
        error: 'refreshToken es obligatorio'
      });
      return;
    }

    const [tokenRows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM refresh_tokens WHERE token = ? LIMIT 1',
      [incomingToken]
    );
    const tokenRecord = tokenRows[0];

    if (!tokenRecord || Number(tokenRecord.expires_at) < Date.now()) {
      res.status(401).json({
        success: false,
        error: 'Refresh token inválido o expirado'
      });
      return;
    }

    let decoded: { rut: string };
    try {
      decoded = jwt.verify(incomingToken, config.jwtRefreshSecret) as { rut: string };
    } catch (_err) {
      res.status(401).json({
        success: false,
        error: 'Firma de refresh token inválida'
      });
      return;
    }

    const [userRows] = await pool.query<RowDataPacket[]>('SELECT * FROM usuarios');
    const usuarioRow = userRows.find(
      (u) => normalizeRut(String(u.rut)) === normalizeRut(decoded.rut)
    );
    if (!usuarioRow) {
      res.status(401).json({
        success: false,
        error: 'Usuario asociado al token no existe'
      });
      return;
    }

    const connection = await pool.getConnection();
    try {
      await connection.beginTransaction();
      const [removed] = await connection.query<ResultSetHeader>(
        'DELETE FROM refresh_tokens WHERE token = ? AND expires_at > ?', [incomingToken, Date.now()]
      );
      if (removed.affectedRows !== 1) {
        await connection.rollback();
        res.status(401).json({ success: false, error: 'La sesión ya fue renovada o expiró' });
        return;
      }
      const payload = await issueTokensForUser(mapUsuarioRow(usuarioRow), connection);
      await connection.commit();
      res.json(payload);
    } catch (err) {
      await connection.rollback();
      throw err;
    } finally {
      connection.release();
    }
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const logout = async (req: Request, res: Response): Promise<void> => {
  try {
    const { refreshToken: incomingToken } = req.body || {};
    if (incomingToken) {
      await pool.query('DELETE FROM refresh_tokens WHERE token = ?', [incomingToken]);
    }
    res.json({ success: true, message: 'Sesión cerrada correctamente' });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const getMe = async (req: Request, res: Response): Promise<void> => {
  if (!req.user) {
    res.status(401).json({ success: false, error: 'No autenticado' });
    return;
  }
  res.json({
    success: true,
    usuario: req.user
  });
};

export const getUsuarios = async (_req: Request, res: Response): Promise<void> => {
  try {
    const [rows] = await pool.query<RowDataPacket[]>(
      'SELECT id, rut, nombre, rol, email FROM usuarios ORDER BY id ASC'
    );
    res.json({
      success: true,
      usuarios: rows
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};
