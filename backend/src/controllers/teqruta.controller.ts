import { Request, Response } from 'express';
import { db } from '../db/database';

export const getTramos = async (req: Request, res: Response): Promise<void> => {
  try {
    const data = db.getData();
    res.json({
      success: true,
      tramos: data.tramosTeqRuta
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const getTramoById = async (req: Request, res: Response): Promise<void> => {
  try {
    const { id } = req.params;
    const data = db.getData();
    const tramo = data.tramosTeqRuta.find((t) => t.id === id);

    if (!tramo) {
      res.status(404).json({ success: false, error: 'Tramo TeqRuta no encontrado' });
      return;
    }

    res.json({
      success: true,
      tramo
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const getConductoresFlota = async (_req: Request, res: Response): Promise<void> => {
  try {
    const data = db.getData();
    res.json({
      success: true,
      conductores: data.conductoresFlota || []
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const updateUbicacionConductor = async (req: Request, res: Response): Promise<void> => {
  try {
    const { id } = req.params;
    const { lat, lng, velocidadKmh, progreso, estado } = req.body;
    const data = db.getData();
    const conductor = (data.conductoresFlota || []).find((c) => c.id === id);

    if (!conductor) {
      res.status(404).json({ success: false, error: 'Conductor no encontrado' });
      return;
    }

    if (typeof lat === 'number') conductor.lat = lat;
    if (typeof lng === 'number') conductor.lng = lng;
    if (typeof velocidadKmh === 'number') conductor.velocidadKmh = velocidadKmh;
    if (typeof progreso === 'number') conductor.progreso = Math.max(0, Math.min(1, progreso));
    if (estado) conductor.estado = estado;
    conductor.ultimaActualizacion = Date.now();

    db.save();

    res.json({
      success: true,
      conductor
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};
