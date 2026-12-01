import dotenv from 'dotenv';
import path from 'path';

dotenv.config({ path: path.resolve(__dirname, '../../.env') });

const backendRoot = path.resolve(__dirname, '../../');

export const config = {
  port: parseInt(process.env.PORT || '3000', 10),
  nodeEnv: process.env.NODE_ENV || 'development',
  jwtSecret: process.env.JWT_SECRET || 'teqmed_secret_key_jwt_super_secure_2026_dsy1105',
  jwtRefreshSecret: process.env.JWT_REFRESH_SECRET || 'teqmed_refresh_secret_key_secure_2026_dsy1105',
  jwtExpiresIn: process.env.JWT_EXPIRES_IN || '2h',
  jwtRefreshExpiresIn: process.env.JWT_REFRESH_EXPIRES_IN || '7d',
  dataFile: process.env.DATA_FILE && path.isAbsolute(process.env.DATA_FILE)
    ? process.env.DATA_FILE
    : path.resolve(backendRoot, process.env.DATA_FILE || 'data/teqgastos_db.json'),
  uploadDir: path.resolve(backendRoot, 'uploads')
};
