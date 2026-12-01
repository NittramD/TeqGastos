import { Router } from 'express';
import { exportarErp, getResumenFinanzas } from '../controllers/finanzas.controller';
import { authenticateToken, requireRole } from '../middleware/auth.middleware';

const router = Router();

router.use(authenticateToken);

router.get('/resumen', requireRole('SUPERVISOR', 'FINANZAS'), getResumenFinanzas);
router.get('/export', requireRole('SUPERVISOR', 'FINANZAS'), exportarErp);

export default router;
