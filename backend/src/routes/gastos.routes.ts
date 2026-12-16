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
import { authenticateToken, verificarPropietario } from '../middleware/auth.middleware';
import { upload } from '../middleware/upload.middleware';

import { validarEscritura } from '../middleware/validacion.middleware';

const router = Router();
const validar = validarEscritura('gasto');
const propietario = verificarPropietario('gasto');
const propietarioRendicion = verificarPropietario('rendicion');

router.use(authenticateToken);

router.get('/', getAllGastos);
router.put('/sync', validar, propietario, syncGastoOutbox);
router.post('/upload', upload.single('foto'), uploadComprobante);
router.get('/rendicion/:rendicionId', propietarioRendicion, getGastosByRendicion);
router.delete('/key/:idempotencyKey', propietario, deleteGastoByKey);
router.get('/:id', propietario, getGastoById);
router.post('/', validar, propietario, createGasto);
router.put('/:id', validar, propietario, updateGasto);
router.patch('/:id/estado', propietario, updateEstadoGasto);
router.delete('/:id', propietario, deleteGasto);

export default router;
