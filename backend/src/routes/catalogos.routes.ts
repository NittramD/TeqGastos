import { Router } from 'express';
import { getCentrosCosto, getCategorias } from '../controllers/catalogos.controller';
import { authenticateToken } from '../middleware/auth.middleware';

const router = Router();

// Catálogos accesibles para usuarios autenticados
router.get('/centros-costo', authenticateToken, getCentrosCosto);
router.get('/categorias', authenticateToken, getCategorias);

export default router;
