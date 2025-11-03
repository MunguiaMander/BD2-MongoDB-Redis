import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router } from '@angular/router';
import { SearchComponent } from './components/search/search.component';
import { ProductListComponent } from './components/product-list/product-list.component';
import { FileUploadComponent } from './components/file-upload/file-upload.component';
import { ApiService } from './services/api.service';
import { ToastModule } from 'primeng/toast';
import { MessageService } from 'primeng/api';
import {MetricsComponent} from './components/metrics/metrics.component';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [
    CommonModule,
    SearchComponent,
    ProductListComponent,
    FileUploadComponent,
    ToastModule,
    MetricsComponent
  ],
  providers: [MessageService, ApiService],
  templateUrl: './app.component.html',
  styleUrl: './app.component.scss'
})
export class AppComponent implements OnInit {
  products: any[] = [];
  totalResults: number = 0;
  loading: boolean = false;
  currentPage: number = 0;
  pageSize: number = 20;
  lastQuery: string = '';
  metricsVisible: boolean = false;
  metricsLoading: boolean = false;
  metrics: any = null;

  constructor(
    private apiService: ApiService,
    private messageService: MessageService,
    private route: ActivatedRoute,
    private router: Router
  ) {}

  ngOnInit() {
    this.route.queryParams.subscribe(params => {
      const search = params['search'] || '';
      const page = params['page'] ? parseInt(params['page'], 10) : 0;

      if (search) {
        this.lastQuery = search;
        this.performSearch(search, page);
      } else {
        this.loadAllProducts(page);
      }
    });
  }

  onSearch(query: string) {
    this.lastQuery = query;
    this.currentPage = 0;
    // Actualizar URL con búsqueda
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { search: query, page: 0 },
      queryParamsHandling: 'merge'
    });
    this.performSearch(query, 0);
  }

  performSearch(query: string, page: number) {
    this.loading = true;
    window.scrollTo(0, 0);
    this.apiService.search(query, page, this.pageSize).subscribe(
      (response) => {
        this.products = response.results || [];
        this.totalResults = response.totalResults || 0;
        this.currentPage = page;
        this.loading = false;

        if (this.products.length === 0) {
          this.messageService.add({
            severity: 'info',
            summary: 'Búsqueda',
            detail: 'No se encontraron resultados'
          });
        }
      },
      (error) => {
        this.loading = false;
        this.messageService.add({
          severity: 'error',
          summary: 'Error en búsqueda',
          detail: error.error?.error || 'Error desconocido'
        });
      }
    );
  }

  loadAllProducts(page: number) {
    this.loading = true;
    window.scrollTo(0, 0);
    this.apiService.getAllProducts(page, this.pageSize).subscribe(
      (response) => {
        this.products = response.results || [];
        this.totalResults = response.totalResults || 0;
        this.currentPage = page;
        this.loading = false;
      },
      (error) => {
        this.loading = false;
        console.error('Error cargando productos:', error);
      }
    );
  }

  onClearSearch() {
    this.lastQuery = '';
    this.currentPage = 0;
    // Limpiar URL completamente
    this.router.navigate(['/'], {
      queryParams: {}
    });
    this.loadAllProducts(0);
  }

  onPageChange(page: number) {
    if (this.lastQuery) {
      this.router.navigate([], {
        relativeTo: this.route,
        queryParams: { search: this.lastQuery, page: page }
      });
      this.performSearch(this.lastQuery, page);
    } else {
      this.router.navigate([], {
        relativeTo: this.route,
        queryParams: { page: page }
      });
      this.loadAllProducts(page);
    }
  }

  onPageSizeChange(newPageSize: number) {
    this.pageSize = newPageSize;
    this.currentPage = 0;
    if (this.lastQuery) {
      this.router.navigate([], {
        relativeTo: this.route,
        queryParams: { search: this.lastQuery, page: 0 }
      });
      this.performSearch(this.lastQuery, 0);
    } else {
      this.router.navigate([], {
        relativeTo: this.route,
        queryParams: { page: 0 }
      });
      this.loadAllProducts(0);
    }
  }

  onFileUpload(csvData: string[][]) {
    this.loading = true;
    this.apiService.loadCsv(csvData).subscribe(
      (response) => {
        this.loading = false;
        this.messageService.add({
          severity: 'success',
          summary: 'Éxito',
          detail: `${response.totalProducts} productos cargados en ${response.totalTimeSeconds.toFixed(2)}s`
        });
        // Recargar todos los productos
        this.onClearSearch();
      },
      (error) => {
        this.loading = false;
        this.messageService.add({
          severity: 'error',
          summary: 'Error al cargar',
          detail: error.error?.error || 'Error desconocido'
        });
      }
    );
  }

  onUploadComplete() {
    this.messageService.add({
      severity: 'success',
      summary: 'Carga completada',
      detail: 'Productos indexados correctamente'
    });
    this.onClearSearch();
  }

  onDataCleared() {
    this.messageService.add({
      severity: 'success',
      summary: 'Base de datos limpiada',
      detail: 'Todos los datos han sido eliminados'
    });
    this.products = [];
    this.totalResults = 0;
    this.lastQuery = '';
    this.currentPage = 0;
  }

  goHome() {
    this.lastQuery = '';
    this.currentPage = 0;
    this.pageSize = 20;
    this.router.navigate(['/'], {
      queryParams: {}
    });
    this.loadAllProducts(0);
  }

  onOpenMetrics() {
    this.metricsVisible = true;
    this.loadMetrics();
  }

  loadMetrics() {
    this.metricsLoading = true;
    this.apiService.getMetrics().subscribe(
      (response) => {
        this.metrics = response;
        this.metricsLoading = false;
      },
      (error) => {
        this.metricsLoading = false;
        this.messageService.add({
          severity: 'error',
          summary: 'Error',
          detail: 'Error cargando metricas'
        });
      }
    );
  }

  onCloseMetrics() {
    this.metricsVisible = false;
  }

  onRefreshMetrics() {
    this.loadMetrics();
  }

}
