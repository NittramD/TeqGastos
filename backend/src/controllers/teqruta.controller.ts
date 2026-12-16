import { Request, Response } from 'express';
import { RowDataPacket } from 'mysql2/promise';
import { pool, mapConductorRow, mapTramoRow } from '../db/database';

export const getTramos = async (_req: Request, res: Response): Promise<void> => {
  try {
    const [rows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM tramos_teqruta ORDER BY id ASC'
    );
    res.json({
      success: true,
      tramos: rows.map(mapTramoRow)
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const getTramoById = async (req: Request, res: Response): Promise<void> => {
  try {
    const { id } = req.params;
    const [rows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM tramos_teqruta WHERE id = ? LIMIT 1',
      [id]
    );

    if (rows.length === 0) {
      res.status(404).json({ success: false, error: 'Tramo TeqRuta no encontrado' });
      return;
    }

    res.json({
      success: true,
      tramo: mapTramoRow(rows[0])
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const getConductoresFlota = async (_req: Request, res: Response): Promise<void> => {
  try {
    const [rows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM conductores_flota ORDER BY id ASC'
    );
    res.json({
      success: true,
      conductores: rows.map(mapConductorRow)
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const updateUbicacionConductor = async (req: Request, res: Response): Promise<void> => {
  try {
    const { id } = req.params;
    const { lat, lng, velocidadKmh, progreso, estado } = req.body;

    const [rows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM conductores_flota WHERE id = ? LIMIT 1',
      [id]
    );

    if (rows.length === 0) {
      res.status(404).json({ success: false, error: 'Conductor no encontrado' });
      return;
    }

    const conductor = mapConductorRow(rows[0]);
    const newLat = typeof lat === 'number' ? lat : conductor.lat;
    const newLng = typeof lng === 'number' ? lng : conductor.lng;
    const newVel = typeof velocidadKmh === 'number' ? velocidadKmh : conductor.velocidadKmh;
    const newProg = typeof progreso === 'number' ? Math.max(0, Math.min(1, progreso)) : conductor.progreso;
    const newEstado = estado || conductor.estado;
    const now = Date.now();

    await pool.query(
      `UPDATE conductores_flota
       SET lat = ?, lng = ?, velocidad_kmh = ?, progreso = ?, estado = ?, ultima_actualizacion = ?
       WHERE id = ?`,
      [newLat, newLng, newVel, newProg, newEstado, now, id]
    );

    res.json({
      success: true,
      conductor: {
        ...conductor,
        lat: newLat,
        lng: newLng,
        velocidadKmh: newVel,
        progreso: newProg,
        estado: newEstado,
        ultimaActualizacion: now
      }
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};
