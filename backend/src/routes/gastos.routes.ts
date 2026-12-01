import { Router } from 'express';
import {
  getAllGastos,
  getGastoById,
  getGastosByRendicion,
  createGasto,
  syncGastoOutbox,
  updateGasto,
  updateEstadoGasto,
  deleteGasto,
  deleteGastoByKey,
  uploadComprobante
} from '../controllers/gastos.controller';
import { authenticateToken } from '../middleware/auth.middleware';
import { upload } from '../middleware/upload.middleware';

const router = Router();

router.use(authenticateToken);

router.get('/', getAllGastos);
router.put('/sync', syncGastoOutbox);
router.post('/upload', upload.single('foto'), uploadComprobante);
router.get('/rendicion/:rendicionId', getGastosByRendicion);
router.delete('/key/:idempotencyKey', deleteGastoByKey);
router.get('/:id', getGastoById);
router.post('/', createGasto);
router.put('/:id', updateGasto);
router.patch('/:id/estado', updateEstadoGasto);
router.delete('/:id', deleteGasto);

export default router;
