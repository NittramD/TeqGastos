import { Request, Response } from 'express';
import { db } from '../db/database';
import { buildRendicionSummaries } from './rendiciones.controller';

export const getResumenFinanzas = async (_req: Request, res: Response): Promise<void> => {
  try {
    const data = db.getData();
    const summaries = data.rendiciones.map((r) => ({
      rendicion: r,
      ...buildRendicionSummaries(r, data.gastos)
    }));

    const pendientesPago = summaries.filter(
      (s) => s.rendicion.estado === 'APROBADA_JEFATURA' || s.rendicion.estado === 'APROBADA_FINANZAS'
    );
    const reembolsadas = summaries.filter((s) => s.rendicion.estado === 'REEMBOLSADA');

    const totalPorPagarClp = pendientesPago.reduce((acc, s) => acc + s.montoReembolso, 0);
    const totalReembolsadoClp = reembolsadas.reduce((acc, s) => acc + s.montoReembolso, 0);
    const totalRendidoGlobalClp = summaries.reduce((acc, s) => acc + s.totalRendido, 0);
    const totalIvaRecuperableClp = data.gastos.reduce((acc, g) => acc + (g.montoIvaClp || 0), 0);

    const gastoPorCentroCosto = data.centrosCosto.map((cc) => {
      const rendsCentro = summaries.filter((s) => s.rendicion.centroCostoId === cc.id);
      const ejecutadoClp = rendsCentro.reduce((acc, s) => acc + s.totalRendido, 0);
      return {
        centroCostoId: cc.id,
        codigo: cc.codigo,
        nombre: cc.nombre,
        ciudad: cc.ciudad,
        presupuestoClp: cc.presupuestoClp,
        ejecutadoClp,
        disponibleClp: cc.presupuestoClp - ejecutadoClp
      };
    });

    res.json({
      success: true,
      resumen: {
        cantidadRendicionesTotales: data.rendiciones.length,
        cantidadPendientesPago: pendientesPago.length,
        cantidadReembolsadas: reembolsadas.length,
        totalRendidoGlobalClp,
        totalPorPagarClp,
        totalReembolsadoClp,
        totalIvaRecuperableClp,
        gastoPorCentroCosto
      }
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const exportarErp = async (req: Request, res: Response): Promise<void> => {
  try {
    const formato = String(req.query.formato || 'json').trim().toLowerCase();
    const estadoParam = typeof req.query.estado === 'string' && req.query.estado.trim() !== ''
      ? req.query.estado.split(',').map((e) => e.trim().toUpperCase())
      : ['APROBADA_JEFATURA', 'APROBADA_FINANZAS', 'REEMBOLSADA'];

    const data = db.getData();
    const filtradas = data.rendiciones.filter((r) => estadoParam.includes(r.estado));

    const registros = filtradas.flatMap((rend) => {
      const centro = data.centrosCosto.find((c) => c.id === rend.centroCostoId);
      const gastos = data.gastos.filter((g) => g.rendicionId === rend.id);
      return gastos.map((g) => ({
        rendicionId: rend.id,
        tituloRendicion: rend.titulo,
        estadoRendicion: rend.estado,
        tecnicoRut: rend.tecnicoRut,
        tecnicoNombre: rend.tecnicoNombre,
        centroCostoCodigo: centro?.codigo || `CC-${rend.centroCostoId}`,
        centroCostoNombre: rend.centroCostoNombre,
        gastoId: g.id,
        fechaGasto: g.fechaGasto,
        categoria: g.categoriaNombre,
        rutProveedor: g.rutProveedor,
        nombreProveedor: g.nombreProveedor,
        nroComprobante: g.nroComprobante,
        formaPago: g.formaPago,
        monedaOrigen: g.tipoMoneda,
        montoOriginal: g.montoOriginal,
        montoNetoClp: g.montoNetoClp,
        montoIvaClp: g.montoIvaClp,
        montoTotalClp: g.montoClp,
        estadoGasto: g.estado
      }));
    });

    if (formato === 'csv') {
      const headers = [
        'ID_RENDICION',
        'ESTADO_RENDICION',
        'RUT_TECNICO',
        'NOMBRE_TECNICO',
        'CODIGO_CC',
        'CENTRO_COSTO',
        'ID_GASTO',
        'FECHA_GASTO',
        'CATEGORIA',
        'RUT_PROVEEDOR',
        'PROVEEDOR',
        'FOLIO_COMPROBANTE',
        'FORMA_PAGO',
        'MONEDA',
        'MONTO_NETO_CLP',
        'IVA_19_CLP',
        'MONTO_TOTAL_CLP',
        'ESTADO_GASTO'
      ];

      const escapeCsv = (val: unknown) => {
        const str = String(val ?? '').replace(/"/g, '""');
        return str.includes(';') || str.includes('"') || str.includes('\n') ? `"${str}"` : str;
      };

      const rows = registros.map((r) =>
        [
          r.rendicionId,
          r.estadoRendicion,
          r.tecnicoRut,
          r.tecnicoNombre,
          r.centroCostoCodigo,
          r.centroCostoNombre,
          r.gastoId,
          r.fechaGasto,
          r.categoria,
          r.rutProveedor,
          r.nombreProveedor,
          r.nroComprobante,
          r.formaPago,
          r.monedaOrigen,
          r.montoNetoClp,
          r.montoIvaClp,
          r.montoTotalClp,
          r.estadoGasto
        ]
          .map(escapeCsv)
          .join(';')
      );

      const csv = [headers.join(';'), ...rows].join('\n');
      res.setHeader('Content-Type', 'text/csv; charset=utf-8');
      res.setHeader('Content-Disposition', `attachment; filename="teqmed_erp_export_${Date.now()}.csv"`);
      res.send(csv);
      return;
    }

    res.json({
      success: true,
      totalComprobantes: registros.length,
      estadosIncluidos: estadoParam,
      generadoEn: new Date().toISOString(),
      registros
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};
