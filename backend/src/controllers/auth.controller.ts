import { Request, Response } from 'express';
import bcrypt from 'bcryptjs';
import jwt from 'jsonwebtoken';
import { db, normalizeRut, UserRole, Usuario } from '../db/database';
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

function issueTokensForUser(usuario: Usuario) {
  const payload: AuthUserPayload = {
    id: usuario.id,
    rut: usuario.rut,
    nombre: usuario.nombre,
    rol: usuario.rol,
    email: usuario.email
  };

  const accessToken = jwt.sign(payload, config.jwtSecret, {
    expiresIn: config.jwtExpiresIn as any
  });

  const refreshTokenValue = jwt.sign({ rut: usuario.rut }, config.jwtRefreshSecret, {
    expiresIn: config.jwtRefreshExpiresIn as any
  });

  const data = db.getData();
  const now = Date.now();
  data.refreshTokens = data.refreshTokens.filter((r) => r.expiresAt > now);
  data.refreshTokens.push({
    token: refreshTokenValue,
    rut: usuario.rut,
    expiresAt: now + 7 * 24 * 60 * 60 * 1000
  });
  db.save();

  return {
    accessToken,
    refreshToken: refreshTokenValue,
    expiresIn: 7200,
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
    const cleanEmail = (email ? String(email).trim().toLowerCase() : `${cleanInputRut.toLowerCase()}@teqmed.cl`);

    const data = db.getData();
    const rutDuplicado = data.usuarios.find((u) => normalizeRut(u.rut) === cleanInputRut);
    if (rutDuplicado) {
      res.status(409).json({
        success: false,
        error: `Ya existe un usuario registrado con el RUT ${formattedRut}`
      });
      return;
    }

    if (email) {
      const emailDuplicado = data.usuarios.find((u) => u.email.toLowerCase() === cleanEmail);
      if (emailDuplicado) {
        res.status(409).json({
          success: false,
          error: `Ya existe un usuario registrado con el correo ${cleanEmail}`
        });
        return;
      }
    }

    const nextId = data.usuarios.length > 0
      ? Math.max(...data.usuarios.map((u) => u.id)) + 1
      : 1;

    const salt = bcrypt.genSaltSync(10);
    const hashedPassword = bcrypt.hashSync(String(clave).trim(), salt);

    const nuevoUsuario: Usuario = {
      id: nextId,
      rut: formattedRut,
      nombre: String(nombre).trim(),
      clave: hashedPassword,
      rol: resolvedRole,
      email: cleanEmail
    };

    data.usuarios.push(nuevoUsuario);
    db.save();

    const authPayload = issueTokensForUser(nuevoUsuario);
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
    const data = db.getData();
    const usuario = data.usuarios.find(
      (u) => normalizeRut(u.rut) === normalizedInputRut
    );

    if (!usuario) {
      res.status(401).json({
        success: false,
        error: 'No existe un usuario registrado con este RUT'
      });
      return;
    }

    const isMatch = bcrypt.compareSync(String(clave), usuario.clave);
    if (!isMatch) {
      res.status(401).json({
        success: false,
        error: 'Contraseña incorrecta para el RUT ingresado'
      });
      return;
    }

    res.json(issueTokensForUser(usuario));
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const refreshToken = async (req: Request, res: Response): Promise<void> => {
  try {
    const { refreshToken } = req.body || {};

    if (!refreshToken) {
      res.status(400).json({
        success: false,
        error: 'refreshToken es obligatorio'
      });
      return;
    }

    const data = db.getData();
    const tokenRecord = data.refreshTokens.find((r) => r.token === refreshToken);

    if (!tokenRecord || tokenRecord.expiresAt < Date.now()) {
      res.status(401).json({
        success: false,
        error: 'Refresh token inválido o expirado'
      });
      return;
    }

    let decoded: { rut: string };
    try {
      decoded = jwt.verify(refreshToken, config.jwtRefreshSecret) as { rut: string };
    } catch (_err) {
      res.status(401).json({
        success: false,
        error: 'Firma de refresh token inválida'
      });
      return;
    }

    const usuario = data.usuarios.find(
      (u) => normalizeRut(u.rut) === normalizeRut(decoded.rut)
    );
    if (!usuario) {
      res.status(401).json({
        success: false,
        error: 'Usuario asociado al token no existe'
      });
      return;
    }

    // Rotación atómica: eliminar el token anterior antes de emitir el nuevo par
    data.refreshTokens = data.refreshTokens.filter((r) => r.token !== refreshToken);
    res.json(issueTokensForUser(usuario));
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const logout = async (req: Request, res: Response): Promise<void> => {
  try {
    const { refreshToken } = req.body || {};
    if (refreshToken) {
      const data = db.getData();
      data.refreshTokens = data.refreshTokens.filter((r) => r.token !== refreshToken);
      db.save();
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
  const users = db.getData().usuarios.map(({ clave, ...u }) => u);
  res.json({
    success: true,
    usuarios: users
  });
};
