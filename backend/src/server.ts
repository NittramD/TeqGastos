import express from 'express';
import cors from 'cors';
import morgan from 'morgan';
import { config } from './config/env';
import { initDatabase, pool } from './db/database';
import authRoutes from './routes/auth.routes';
import catalogosRoutes from './routes/catalogos.routes';
import rendicionesRoutes from './routes/rendiciones.routes';
import gastosRoutes from './routes/gastos.routes';
import teqrutaRoutes from './routes/teqruta.routes';
import finanzasRoutes from './routes/finanzas.routes';
import { openApiSpec, renderSwaggerHtml } from './docs/openapi';
import { errorHandler, notFoundHandler } from './middleware/error.middleware';

const app = express();

// Middlewares globales
app.use(cors({
  origin: '*',
  methods: ['GET', 'POST', 'PUT', 'PATCH', 'DELETE', 'OPTIONS'],
  allowedHeaders: ['Content-Type', 'Authorization', 'X-Requested-With', 'Idempotency-Key']
}));
app.use(morgan('dev'));
app.use(express.json({ limit: '15mb' }));
app.use(express.urlencoded({ extended: true, limit: '15mb' }));

// Servidor de archivos estáticos para comprobantes subidos
app.use('/uploads', express.static(config.uploadDir));

// Healthcheck con verificación en vivo de MySQL (XAMPP)
app.get('/api/v1/health', async (_req, res) => {
  try {
    await pool.query('SELECT 1');
    res.json({
      status: 'online',
      servicio: 'TeqGastos API',
      empresa: 'TEQMED SpA',
      version: '1.2.0',
      database: `mysql://${config.db.host}:${config.db.port}/${config.db.database}`,
      entorno: config.nodeEnv,
      timestamp: new Date().toISOString(),
      uptimeSegundos: Math.floor(process.uptime())
    });
  } catch (err: any) {
    res.status(503).json({
      status: 'degraded',
      servicio: 'TeqGastos API',
      error: `Sin conexión a MySQL (${config.db.database}): ${err.message}`
    });
  }
});

// Documentación interactiva OpenAPI 3.0 / Swagger UI
app.get('/api/v1/openapi.json', (_req, res) => {
  res.json(openApiSpec);
});
app.get('/api/v1/docs', (_req, res) => {
  res.setHeader('Content-Type', 'text/html; charset=utf-8');
  res.send(renderSwaggerHtml());
});

// Rutas de la API v1
app.use('/api/v1/auth', authRoutes);
app.use('/api/v1/catalogos', catalogosRoutes);
app.use('/api/v1/rendiciones', rendicionesRoutes);
app.use('/api/v1/gastos', gastosRoutes);
app.use('/api/v1/teqruta', teqrutaRoutes);
app.use('/api/v1/finanzas', finanzasRoutes);

// Manejo de errores
app.use(notFoundHandler);
app.use(errorHandler);

// Iniciar servidor solo si es ejecutado directamente
if (require.main === module) {
  const PORT = config.port;
  initDatabase()
    .then(() => {
      app.listen(PORT, process.env.API_HOST || '0.0.0.0', () => {
        console.log(`====================================================`);
        console.log(`🚀 TEQMED SpA - TeqGastos REST API v1.2.0 iniciada`);
        console.log(`🗄️  MySQL XAMPP:      ${config.db.host}:${config.db.port}/${config.db.database}`);
        console.log(`🌐 Local:            http://localhost:${PORT}`);
        console.log(`📱 Android Emulator: http://10.0.2.2:${PORT}`);
        console.log(`📘 Swagger Docs:     http://localhost:${PORT}/api/v1/docs`);
        console.log(`🩺 Healthcheck:      http://localhost:${PORT}/api/v1/health`);
        console.log(`====================================================`);
      });
    })
    .catch((err) => {
      console.error('❌ Error al inicializar MySQL (verifica que MySQL esté iniciado en XAMPP):', err.message);
      process.exit(1);
    });
}

export default app;
