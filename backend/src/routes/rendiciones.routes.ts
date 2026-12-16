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
import { authenticateToken, verificarPropietario } from '../middleware/auth.middleware';

import { validarEscritura } from '../middleware/validacion.middleware';

const router = Router();
const validar = validarEscritura('rendicion');
const propietario = verificarPropietario('rendicion');

router.use(authenticateToken);

router.get('/', getRendiciones);
router.put('/sync', validar, propietario, syncRendicionOutbox);
router.get('/key/:idempotencyKey', propietario, getRendicionByKey);
router.get('/:id/auditoria', propietario, getAuditoriaByRendicion);
router.get('/:id', propietario, getRendicionById);
router.post('/', validar, propietario, createRendicion);
router.put('/:id', validar, propietario, updateRendicion);
router.patch('/:id/estado', propietario, updateEstado);
router.delete('/:id', propietario, deleteRendicion);

export default router;
