import { Request, Response } from 'express';
import { db } from '../db/database';

export const getCentrosCosto = async (req: Request, res: Response): Promise<void> => {
  try {
    const data = db.getData();
    res.json({
      success: true,
      centrosCosto: data.centrosCosto
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const getCategorias = async (req: Request, res: Response): Promise<void> => {
  try {
    const data = db.getData();
    res.json({
      success: true,
      categorias: data.categoriasGasto
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};
