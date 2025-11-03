import { Component, Input, Output, EventEmitter } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { TableModule } from 'primeng/table';
import { PaginatorModule } from 'primeng/paginator';

@Component({
  selector: 'app-product-list',
  standalone: true,
  imports: [CommonModule, FormsModule, TableModule, PaginatorModule],
  templateUrl: './product-list.component.html',
  styleUrl: './product-list.component.scss'
})
export class ProductListComponent {
  @Input() products: any[] = [];
  @Input() totalResults: number = 0;
  @Input() loading: boolean = false;
  @Input() pageSize: number = 20;

  @Output() onPageChange = new EventEmitter<number>();
  @Output() onPageSizeChanged = new EventEmitter<number>();

  currentPage: number = 0;
  Math = Math;

  getTotalPages(): number {
    return Math.ceil(this.totalResults / this.pageSize);
  }

  onPageChangeEvent(event: any) {
    this.currentPage = event.page;
    this.onPageChange.emit(this.currentPage);
  }

  onPageSizeChange() {
    this.currentPage = 0;
    this.onPageSizeChanged.emit(this.pageSize);
  }
}
