import {
  Alert,
  Box,
  Button,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Divider,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import { useEffect, useState } from 'react';
import { normalizeApiError } from '../../../api/errors';
import { formatDate, formatMoney } from '../../../lib/format';
import { StateView } from '../../../shared/components/StateView';
import {
  EXPENSE_SOURCE_LABEL,
  EXPENSE_STATUS_LABEL,
  fetchExpenseAttachmentBlobApi,
  type ExpenseAttachment,
  type ExpenseStatus,
} from '../api';
import {
  useAddExpenseAttachments,
  useApproveExpense,
  useCancelExpense,
  useExpenseDetail,
  useRejectExpense,
} from '../hooks';
import { validateExpenseFiles } from '../schemas';

interface Props {
  claimId: number | null;
  canDecide: boolean;
  onClose: () => void;
  onActionSuccess: (message: string) => void;
}

const STATUS_COLOR: Record<ExpenseStatus, 'warning' | 'success' | 'error' | 'default'> = {
  SUBMITTED: 'warning',
  APPROVED: 'success',
  REJECTED: 'error',
  CANCELLED: 'default',
};

function SecureAttachmentThumbnail({
  claimId,
  attachment,
  onOpenFull,
}: {
  claimId: number;
  attachment: ExpenseAttachment;
  onOpenFull: (url: string, name: string) => void;
}) {
  const [thumbUrl, setThumbUrl] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    let createdUrl: string | null = null;
    fetchExpenseAttachmentBlobApi(claimId, attachment.id, attachment.hasThumbnail)
      .then((blob) => {
        if (!active) return;
        createdUrl = URL.createObjectURL(blob);
        setThumbUrl(createdUrl);
      })
      .catch(() => {
        if (active) setThumbUrl(null);
      });
    return () => {
      active = false;
      if (createdUrl) URL.revokeObjectURL(createdUrl);
    };
  }, [claimId, attachment.id, attachment.hasThumbnail]);

  const handleOpenFull = async () => {
    const blob = await fetchExpenseAttachmentBlobApi(claimId, attachment.id, false);
    const fullUrl = URL.createObjectURL(blob);
    onOpenFull(fullUrl, attachment.originalName);
  };

  return (
    <Box
      onClick={handleOpenFull}
      sx={{
        border: '1px solid',
        borderColor: 'divider',
        borderRadius: 1.5,
        overflow: 'hidden',
        cursor: 'pointer',
        height: 120,
        bgcolor: 'action.hover',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        '&:hover': { borderColor: 'primary.main', boxShadow: 2 },
      }}
    >
      {thumbUrl ? (
        <Box
          component="img"
          src={thumbUrl}
          alt={attachment.originalName}
          sx={{ width: '100%', height: '100%', objectFit: 'cover' }}
        />
      ) : (
        <Typography variant="caption" color="text.secondary">
          Đang tải ảnh...
        </Typography>
      )}
    </Box>
  );
}

export function ExpenseDetailDialog({ claimId, canDecide, onClose, onActionSuccess }: Props) {
  const detailQuery = useExpenseDetail(claimId);
  const approveMutation = useApproveExpense();
  const rejectMutation = useRejectExpense();
  const cancelMutation = useCancelExpense();
  const addAttachmentsMutation = useAddExpenseAttachments();

  const [rejectOpen, setRejectOpen] = useState(false);
  const [rejectReason, setRejectReason] = useState('');
  const [uploadError, setUploadError] = useState<string | null>(null);
  const [lightbox, setLightbox] = useState<{ url: string; name: string } | null>(null);

  const closeLightbox = () => {
    if (lightbox) {
      URL.revokeObjectURL(lightbox.url);
    }
    setLightbox(null);
  };

  const detail = detailQuery.data;
  const claim = detail?.claim;

  const handleApprove = async () => {
    if (!claim) return;
    await approveMutation.mutateAsync({ id: claim.id, version: claim.version });
    onActionSuccess(`Đã duyệt hoàn ứng ${claim.code}.`);
  };

  const handleReject = async () => {
    if (!claim || !rejectReason.trim()) return;
    await rejectMutation.mutateAsync({
      id: claim.id,
      reason: rejectReason.trim(),
      version: claim.version,
    });
    setRejectOpen(false);
    setRejectReason('');
    onActionSuccess(`Đã từ chối hoàn ứng ${claim.code}.`);
  };

  const handleCancel = async () => {
    if (!claim) return;
    await cancelMutation.mutateAsync({ id: claim.id, version: claim.version });
    onActionSuccess(`Đã hủy đề nghị hoàn ứng ${claim.code}.`);
  };

  const handleAddFiles = async (e: React.ChangeEvent<HTMLInputElement>) => {
    if (!claim) return;
    const files = Array.from(e.target.files ?? []);
    if (files.length === 0) return;
    const err = validateExpenseFiles(files, false);
    if (err) {
      setUploadError(err);
      return;
    }
    setUploadError(null);
    await addAttachmentsMutation.mutateAsync({ id: claim.id, files });
    e.target.value = '';
    onActionSuccess('Đã bổ sung ảnh hóa đơn.');
  };

  const actionError =
    approveMutation.error ??
    rejectMutation.error ??
    cancelMutation.error ??
    addAttachmentsMutation.error;

  return (
    <>
      <Dialog open={claimId !== null} onClose={onClose} fullWidth maxWidth="md">
        <DialogTitle>
          {claim ? `Chi tiết hoàn ứng ${claim.code}` : 'Chi tiết hoàn ứng'}
        </DialogTitle>
        <DialogContent>
          {detailQuery.isLoading || detailQuery.isError || !claim ? (
            <StateView
              loading={detailQuery.isLoading}
              error={detailQuery.isError ? normalizeApiError(detailQuery.error).detail : null}
              onRetry={() => detailQuery.refetch()}
            />
          ) : (
            <Stack spacing={2} sx={{ mt: 0.5 }}>
              {actionError && (
                <Alert severity="error">{normalizeApiError(actionError).detail}</Alert>
              )}
              {uploadError && <Alert severity="warning">{uploadError}</Alert>}

              <Stack
                direction={{ xs: 'column', sm: 'row' }}
                spacing={1.5}
                sx={{ justifyContent: 'space-between', alignItems: { sm: 'center' } }}
              >
                <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
                  <Chip
                    color={STATUS_COLOR[claim.status]}
                    label={EXPENSE_STATUS_LABEL[claim.status]}
                  />
                  <Chip variant="outlined" size="small" label={EXPENSE_SOURCE_LABEL[claim.source]} />
                </Stack>
                <Typography variant="h5" color="primary.main" sx={{ fontWeight: 700 }}>
                  {formatMoney(claim.amount)}
                </Typography>
              </Stack>

              <Divider />

              <Box
                sx={{
                  display: 'grid',
                  gridTemplateColumns: { xs: '1fr', sm: '1fr 1fr' },
                  gap: 1.5,
                }}
              >
                <Typography variant="body2">
                  Nhân viên: <strong>{claim.employeeName}</strong> ({claim.employeeCode})
                </Typography>
                <Typography variant="body2">
                  Ngày chi: <strong>{formatDate(claim.spentOn)}</strong>
                </Typography>
                <Typography variant="body2">
                  Phiếu sửa chữa: <strong>{claim.ticketCode ?? 'Không gắn phiếu'}</strong>
                </Typography>
                <Typography variant="body2">
                  Ngày gửi: <strong>{formatDate(claim.createdAt)}</strong>
                </Typography>
              </Box>

              <Box>
                <Typography variant="caption" color="text.secondary">
                  Nội dung chi tiêu
                </Typography>
                <Typography variant="body1" sx={{ whiteSpace: 'pre-wrap' }}>
                  {claim.description}
                </Typography>
              </Box>

              {claim.rejectReason && (
                <Alert severity="error">
                  <strong>Lý do từ chối:</strong> {claim.rejectReason}
                </Alert>
              )}

              <Divider />

              <Box>
                <Stack
                  direction="row"
                  sx={{ justifyContent: 'space-between', alignItems: 'center', mb: 1 }}
                >
                  <Typography variant="subtitle2" sx={{ fontWeight: 700 }}>
                    Ảnh hóa đơn ({detail.attachments.length}) — bấm vào ảnh để phóng to
                  </Typography>
                  {(canDecide || claim.status === 'SUBMITTED') && (
                    <Button
                      size="small"
                      variant="outlined"
                      component="label"
                      disabled={addAttachmentsMutation.isPending}
                    >
                      + Thêm ảnh
                      <input
                        hidden
                        type="file"
                        accept="image/jpeg,image/png,image/webp"
                        multiple
                        onChange={handleAddFiles}
                      />
                    </Button>
                  )}
                </Stack>

                {detail.attachments.length === 0 ? (
                  <Typography variant="body2" color="text.secondary">
                    Không có ảnh đính kèm.
                  </Typography>
                ) : (
                  <Box
                    sx={{
                      display: 'grid',
                      gridTemplateColumns: 'repeat(auto-fill, minmax(140px, 1fr))',
                      gap: 1.5,
                    }}
                  >
                    {detail.attachments.map((att) => (
                      <SecureAttachmentThumbnail
                        key={att.id}
                        claimId={claim.id}
                        attachment={att}
                        onOpenFull={(url, name) => setLightbox({ url, name })}
                      />
                    ))}
                  </Box>
                )}
              </Box>
            </Stack>
          )}
        </DialogContent>
        <DialogActions>
          {claim && claim.status === 'SUBMITTED' && canDecide && (
            <>
              <Button
                color="error"
                variant="outlined"
                onClick={() => {
                  setRejectReason('');
                  setRejectOpen(true);
                }}
              >
                Từ chối
              </Button>
              <Button
                color="success"
                variant="contained"
                disabled={approveMutation.isPending}
                onClick={handleApprove}
              >
                {approveMutation.isPending ? 'Đang duyệt...' : 'Duyệt hoàn ứng'}
              </Button>
            </>
          )}
          {claim && claim.status === 'SUBMITTED' && !canDecide && (
            <Button
              color="error"
              variant="outlined"
              disabled={cancelMutation.isPending}
              onClick={handleCancel}
            >
              Hủy đề nghị
            </Button>
          )}
          <Button onClick={onClose}>Đóng</Button>
        </DialogActions>
      </Dialog>

      {/* Dialog nhập lý do từ chối */}
      <Dialog open={rejectOpen} onClose={() => setRejectOpen(false)} fullWidth maxWidth="xs">
        <DialogTitle>Từ chối đề nghị hoàn ứng</DialogTitle>
        <DialogContent>
          <TextField
            autoFocus
            margin="dense"
            label="Lý do từ chối *"
            fullWidth
            multiline
            minRows={2}
            value={rejectReason}
            onChange={(e) => setRejectReason(e.target.value)}
          />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setRejectOpen(false)}>Hủy</Button>
          <Button
            color="error"
            variant="contained"
            disabled={!rejectReason.trim() || rejectMutation.isPending}
            onClick={handleReject}
          >
            Xác nhận từ chối
          </Button>
        </DialogActions>
      </Dialog>

      {/* Lightbox phóng to ảnh hóa đơn */}
      <Dialog open={!!lightbox} onClose={closeLightbox} maxWidth="lg">
        <DialogTitle>{lightbox?.name}</DialogTitle>
        <DialogContent>
          {lightbox && (
            <Box
              component="img"
              src={lightbox.url}
              alt={lightbox.name}
              sx={{ maxWidth: '100%', maxHeight: '75vh', display: 'block', mx: 'auto' }}
            />
          )}
        </DialogContent>
        <DialogActions>
          <Button onClick={closeLightbox}>Đóng</Button>
        </DialogActions>
      </Dialog>
    </>
  );
}
