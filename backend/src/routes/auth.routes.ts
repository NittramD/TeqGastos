import { Router } from 'express';
import {
  register,
  login,
  refreshToken,
  logout,
  getMe,
  getUsuarios
} from '../controllers/auth.controller';
import { authenticateToken } from '../middleware/auth.middleware';

const router = Router();

// Rutas públicas
router.post('/register', register);
router.post('/login', login);
router.post('/refresh', refreshToken);
router.post('/logout', logout);

// Rutas protegidas
router.get('/me', authenticateToken, getMe);
router.get('/usuarios', authenticateToken, getUsuarios);

export default router;
