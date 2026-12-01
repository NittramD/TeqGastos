import express from 'express';
import cors from 'cors';
import morgan from 'morgan';
import path from 'path';
import { config } from './config/env';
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
const uploadsPath = path.resolve(__dirname, '../uploads');
app.use('/uploads', express.static(uploadsPath));

// Healthcheck
app.get('/api/v1/health', (_req, res) => {
  res.json({
    status: 'online',
    servicio: 'TeqGastos API',
    empresa: 'TEQMED SpA',
    version: '1.1.0',
    entorno: config.nodeEnv,
    timestamp: new Date().toISOString(),
    uptimeSegundos: Math.floor(process.uptime())
  });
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
  app.listen(PORT, '0.0.0.0', () => {
    console.log(`====================================================`);
    console.log(`🚀 TEQMED SpA - TeqGastos REST API v1.1.0 iniciada`);
    console.log(`🌐 Local:            http://localhost:${PORT}`);
    console.log(`📱 Android Emulator: http://10.0.2.2:${PORT}`);
    console.log(`📘 Swagger Docs:     http://localhost:${PORT}/api/v1/docs`);
    console.log(`🩺 Healthcheck:      http://localhost:${PORT}/api/v1/health`);
    console.log(`====================================================`);
  });
}

export default app;
