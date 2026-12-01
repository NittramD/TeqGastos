import { Router } from 'express';
import {
  getTramos,
  getTramoById,
  getConductoresFlota,
  updateUbicacionConductor
} from '../controllers/teqruta.controller';
import { authenticateToken } from '../middleware/auth.middleware';

const router = Router();

router.use(authenticateToken);

router.get('/tramos', getTramos);
router.get('/tramos/:id', getTramoById);
router.get('/conductores', getConductoresFlota);
router.patch('/conductores/:id/ubicacion', updateUbicacionConductor);

export default router;
