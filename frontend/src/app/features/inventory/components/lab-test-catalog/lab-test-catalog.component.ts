import { Component, OnInit, AfterViewInit, ViewChild } from '@angular/core';
import { MatTableDataSource } from '@angular/material/table';
import { MatPaginator } from '@angular/material/paginator';
import { MatSort } from '@angular/material/sort';
import { MatDialog } from '@angular/material/dialog';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Router } from '@angular/router';
import { InventoryService } from '../../services/inventory.service';
import { AuthService } from '../../../../core/services/auth.service';
import { LabTest } from '../../models/inventory.model';
import { ConfirmDialogComponent } from '../../../../shared/components/confirm-dialog/confirm-dialog.component';

@Component({
  selector: 'app-lab-test-catalog',
  templateUrl: './lab-test-catalog.component.html',
  styleUrls: ['./lab-test-catalog.component.scss']
})
export class LabTestCatalogComponent implements OnInit, AfterViewInit {
  dataSource = new MatTableDataSource<LabTest>();
  displayedColumns = ['code', 'name', 'price', 'turnaroundHours', 'description', 'actions'];
  loading = true;
  role: string | null = null;

  @ViewChild(MatPaginator) paginator!: MatPaginator;
  @ViewChild(MatSort) sort!: MatSort;

  constructor(
    private invService: InventoryService,
    public auth: AuthService,
    private router: Router,
    private dialog: MatDialog,
    private snack: MatSnackBar
  ) {}

  ngOnInit(): void {
    this.role = this.auth.role;
    this.invService.getTests().subscribe({
      next: tests => {
        this.dataSource.data = tests;
        this.loading = false;
      },
      error: () => { this.loading = false; }
    });
  }

  ngAfterViewInit(): void {
    this.dataSource.paginator = this.paginator;
    this.dataSource.sort = this.sort;
  }

  applyFilter(e: Event): void {
    this.dataSource.filter = (e.target as HTMLInputElement).value.trim().toLowerCase();
  }

  edit(id: number): void { this.router.navigate(['/inventory/tests', id, 'edit']); }
  addNew(): void { this.router.navigate(['/inventory/tests/new']); }

  deleteTest(test: LabTest): void {
    const ref = this.dialog.open(ConfirmDialogComponent, {
      data: {
        title: 'Delete Lab Test?',
        message: `"${test.name}" (${test.code}) will be permanently removed from the catalog. This cannot be undone.`,
        confirmLabel: 'Delete',
        confirmColor: 'warn'
      }
    });
    ref.afterClosed().subscribe(confirmed => {
      if (!confirmed) return;
      this.invService.deleteTest(test.id).subscribe({
        next: () => {
          this.dataSource.data = this.dataSource.data.filter(t => t.id !== test.id);
          this.snack.open(`"${test.name}" deleted.`, 'Close', { duration: 3000, panelClass: 'snack-success' });
        }
      });
    });
  }
}
