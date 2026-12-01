import { Router } from 'express';
import {
  getRendiciones,
  getRendicionById,
  getRendicionByKey,
  createRendicion,
  syncRendicionOutbox,
  updateRendicion,
  updateEstado,
  getAuditoriaByRendicion,
  deleteRendicion
} from '../controllers/rendiciones.controller';
import { authenticateToken } from '../middleware/auth.middleware';

const router = Router();

router.use(authenticateToken);

router.get('/', getRendiciones);
router.put('/sync', syncRendicionOutbox);
router.get('/key/:idempotencyKey', getRendicionByKey);
router.get('/:id/auditoria', getAuditoriaByRendicion);
router.get('/:id', getRendicionById);
router.post('/', createRendicion);
router.put('/:id', updateRendicion);
router.patch('/:id/estado', updateEstado);
router.delete('/:id', deleteRendicion);

export default router;
