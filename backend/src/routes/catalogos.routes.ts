import { Router } from 'express';
import { getAllCatalogos, getCentrosCosto, getCategorias } from '../controllers/catalogos.controller';

const router = Router();

// Catálogos maestros servidos desde MySQL para poblar combo boxes y selectores desde la API
router.get('/', getAllCatalogos);
router.get('/centros-costo', getCentrosCosto);
router.get('/categorias', getCategorias);

export default router;
