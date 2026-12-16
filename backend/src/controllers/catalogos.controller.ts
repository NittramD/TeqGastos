import { Request, Response } from 'express';
import { RowDataPacket } from 'mysql2/promise';
import { pool, mapCategoriaRow, mapCentroCostoRow } from '../db/database';

export const getCentrosCosto = async (_req: Request, res: Response): Promise<void> => {
  try {
    const [rows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM centros_costo ORDER BY id ASC'
    );
    res.json({
      success: true,
      centrosCosto: rows.map(mapCentroCostoRow)
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const getCategorias = async (_req: Request, res: Response): Promise<void> => {
  try {
    const [rows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM categorias_gasto ORDER BY id ASC'
    );
    res.json({
      success: true,
      categorias: rows.map(mapCategoriaRow)
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const getAllCatalogos = async (_req: Request, res: Response): Promise<void> => {
  try {
    const [ccRows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM centros_costo ORDER BY id ASC'
    );
    const [catRows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM categorias_gasto ORDER BY id ASC'
    );

    res.json({
      success: true,
      centrosCosto: ccRows.map(mapCentroCostoRow),
      categorias: catRows.map(mapCategoriaRow),
      monedas: [
        { codigo: 'CLP', simbolo: '$', nombre: 'Peso Chileno' },
        { codigo: 'UF', simbolo: 'UF', nombre: 'Unidad de Fomento' },
        { codigo: 'USD', simbolo: 'USD$', nombre: 'Dólar Estadounidense' }
      ],
      formasPago: [
        { codigo: 'REEMBOLSO_PROPIO', nombreCorto: 'Reembolso al Técnico', descripcion: 'Pagado con recursos propios del técnico' },
        { codigo: 'FONDO_POR_RENDIR', nombreCorto: 'Fondo por Rendir', descripcion: 'Descontado de anticipo o fondo asignado' },
        { codigo: 'TARJETA_CORPORATIVA', nombreCorto: 'Tarjeta Corporativa', descripcion: 'Pagado con tarjeta empresa TEQMED' }
      ],
      roles: [
        { codigo: 'TECNICO', nombre: 'Técnico de Terreno' },
        { codigo: 'SUPERVISOR', nombre: 'Jefatura de Servicio Técnico' },
        { codigo: 'FINANZAS', nombre: 'Finanzas y Contabilidad' }
      ]
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};
