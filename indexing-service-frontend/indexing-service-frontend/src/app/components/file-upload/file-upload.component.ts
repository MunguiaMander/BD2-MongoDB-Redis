import { Component, Output, EventEmitter } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ButtonModule } from 'primeng/button';
import { ProgressBarModule } from 'primeng/progressbar';
import { ApiService } from '../../services/api.service';

@Component({
  selector: 'app-file-upload',
  standalone: true,
  imports: [CommonModule, FormsModule, ButtonModule, ProgressBarModule],
  templateUrl: './file-upload.component.html',
  styleUrl: './file-upload.component.scss'
})
export class FileUploadComponent {
  selectedFile: File | null = null;
  loading: boolean = false;
  progress: number = 0;
  message: string = '';
  messageType: 'success' | 'error' = 'success';
  totalProducts: number = 0;
  processedProducts: number = 0;

  @Output() onUpload = new EventEmitter<string[][]>();
  @Output() onUploadComplete = new EventEmitter<void>();
  @Output() onDataCleared = new EventEmitter<void>();
  @Output() onOpenMetrics = new EventEmitter<void>();


  constructor(private apiService: ApiService) {}

  onFileSelected(event: any) {
    const file = event.target.files[0];
    if (file) {
      console.log('Archivo seleccionado:', file.name);
      console.log('Tamaño:', file.size, 'bytes');
      this.selectedFile = file;
      this.message = `Archivo seleccionado: ${file.name} (${(file.size / 1024 / 1024).toFixed(2)} MB)`;
      this.messageType = 'success';
    }
  }

  upload() {
    if (!this.selectedFile) {
      this.message = 'Selecciona un archivo';
      this.messageType = 'error';
      return;
    }

    this.loading = true;
    this.progress = 0;
    this.message = 'Procesando archivo...';
    this.totalProducts = 0;
    this.processedProducts = 0;

    const CHUNK_SIZE = 50000;
    const file = this.selectedFile;
    const startTime = Date.now();

    this.streamAndProcessFile(file, CHUNK_SIZE, startTime);
  }

  streamAndProcessFile(file: File, chunkSize: number, startTime: number) {
    const reader = new FileReader();
    let buffer = '';
    let offset = 0;
    let chunkNumber = 0;
    let lineBuffer = '';
    let isFirstChunk = true;
    let headerLine = '';
    const fileSize = file.size;
    const BLOCK_SIZE = 1024 * 1024;
    let headerSent = false;

    const readNextBlock = () => {
      if (offset >= fileSize) {
        if (lineBuffer.trim()) {
          const lastRows = this.parseCSVFromString(lineBuffer);
          this.sendChunk(lastRows, chunkNumber, 0, startTime, true, headerLine, false);
        } else {
          this.finishLoading(startTime);
        }
        return;
      }

      const end = Math.min(offset + BLOCK_SIZE, fileSize);
      const blob = file.slice(offset, end);

      reader.onload = (e: any) => {
        buffer += e.target.result;
        offset = end;

        const lines = buffer.split('\n');
        buffer = lines.pop() || '';

        const completedLines = lines.filter(line => line.trim() !== '');

        if (isFirstChunk && completedLines.length > 0) {
          headerLine = completedLines[0];
          isFirstChunk = false;
          completedLines.shift();
        }

        for (const line of completedLines) {
          lineBuffer += (lineBuffer ? '\n' : '') + line;
        }

        const lineCount = lineBuffer.split('\n').length;
        if (lineCount >= chunkSize) {
          const linesToSend = lineBuffer.split('\n').slice(0, chunkSize).join('\n');
          const remaining = lineBuffer.split('\n').slice(chunkSize).join('\n');

          chunkNumber++;
          const parsedRows = this.parseCSVFromString(linesToSend);
          this.sendChunk(
            parsedRows,
            chunkNumber,
            0,
            startTime,
            false,
            headerLine,
            !headerSent
          );

          if (!headerSent) {
            headerSent = true;
          }

          lineBuffer = remaining;
        }

        const progress = Math.round((offset / fileSize) * 100);
        this.progress = progress;
        this.message = `Procesando ${this.processedProducts} productos (${progress}%)`;

        readNextBlock();
      };

      reader.onerror = () => {
        this.message = 'Error al leer el archivo';
        this.messageType = 'error';
        this.loading = false;
      };

      reader.readAsText(blob);
    };

    readNextBlock();
  }

  parseCSVFromString(csvString: string): string[][] {
    const lines = csvString.split('\n').filter(line => line.trim() !== '');
    return this.parseCSV(lines);
  }

  parseCSV(lines: string[]): string[][] {
    return lines.map(line => {
      const result = [];
      let current = '';
      let insideQuotes = false;

      for (let i = 0; i < line.length; i++) {
        const char = line[i];

        if (char === '"') {
          insideQuotes = !insideQuotes;
        } else if (char === ',' && !insideQuotes) {
          result.push(current.trim());
          current = '';
        } else {
          current += char;
        }
      }
      result.push(current.trim());
      return result;
    });
  }

  sendChunk(rows: string[][], chunkNumber: number, totalChunks: number, startTime: number, isLast: boolean, headerLine: string, includeHeader: boolean) {
    let dataToSend = rows;

    if (includeHeader) {
      const headerArray = headerLine.split(',').map(h => h.trim());
      dataToSend = [headerArray, ...rows];
    }

    console.log(`Enviando chunk ${chunkNumber} (${rows.length} productos, header: ${includeHeader})`);

    this.apiService.loadCsvChunk(dataToSend, chunkNumber, totalChunks).subscribe(
      (response) => {
        this.processedProducts += response.productsInChunk || 0;
        this.progress = Math.round((this.processedProducts / (this.processedProducts + 1)) * 100);
        this.message = `Procesando... ${this.processedProducts} productos (${this.progress}%)`;

        if (isLast) {
          this.finishLoading(startTime);
        }
      },
      (error) => {
        console.error(`Error en chunk ${chunkNumber}:`, error);
        this.message = `Error en chunk ${chunkNumber}`;
        this.messageType = 'error';
        this.loading = false;
      }
    );
  }

  finishLoading(startTime: number) {
    this.loading = false;
    this.progress = 100;
    const duration = ((Date.now() - startTime) / 1000).toFixed(2);
    this.message = `Completado en ${duration}s. ${this.processedProducts} productos indexados`;
    this.messageType = 'success';
    this.selectedFile = null;
    this.onUploadComplete.emit();
  }

  clearDatabase() {
    if (!confirm('Esto borrará TODO (MongoDB + Redis)')) {
      return;
    }

    this.loading = true;
    this.progress = 0;
    this.message = 'Limpiando base de datos';
    this.messageType = 'success';

    this.apiService.clearDatabase().subscribe(
      (response) => {
        this.loading = false;
        this.progress = 100;
        this.message = 'Base de datos limpiada completamente';
        this.messageType = 'success';
        this.selectedFile = null;
        this.processedProducts = 0;
        this.totalProducts = 0;

        this.onDataCleared.emit();
      },
      (error) => {
        this.loading = false;
        this.progress = 0;
        this.message = 'Error limpiando base de datos';
        this.messageType = 'error';
        console.error('Error:', error);
      }
    );
  }

  openMetrics() {
    this.onOpenMetrics.emit();
  }

}
